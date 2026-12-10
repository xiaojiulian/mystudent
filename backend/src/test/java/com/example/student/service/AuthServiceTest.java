package com.example.student.service;

import com.example.student.dto.LoginDTO;
import com.example.student.entity.SysUser;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.SysUserMapper;
import com.example.student.security.JwtUtil;
import com.example.student.vo.LoginVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private CaptchaService captchaService;
    private SysUserMapper sysUserMapper;
    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private PasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private AuthService authService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        captchaService = mock(CaptchaService.class);
        sysUserMapper = mock(SysUserMapper.class);
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        passwordEncoder = new BCryptPasswordEncoder();
        jwtUtil = new JwtUtil("unit-test-secret-key-with-at-least-32-bytes-length", 30);
        authService = new AuthService(captchaService, sysUserMapper, passwordEncoder, jwtUtil, redisTemplate);
    }

    private SysUser buildUser(int status) {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("admin");
        user.setPassword(passwordEncoder.encode("123456"));
        user.setRealName("系统管理员");
        user.setRole("ADMIN");
        user.setStatus(status);
        return user;
    }

    private LoginDTO loginDTO() {
        return new LoginDTO("admin", "123456", "captcha-id", "A2B3");
    }

    @Test
    void shouldLoginWithCorrectPassword() {
        doNothing().when(captchaService).verify("captcha-id", "A2B3");
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser(1));

        LoginVO result = authService.login(loginDTO());

        assertFalse(result.token().isBlank());
        assertEquals("ADMIN", result.user().role());
        assertEquals("系统管理员", result.user().realName());
        assertEquals(1800, result.expiresIn());
    }

    @Test
    void shouldRejectWrongPassword() {
        doNothing().when(captchaService).verify("captcha-id", "A2B3");
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser(1));

        LoginDTO wrong = new LoginDTO("admin", "wrong-password", "captcha-id", "A2B3");
        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(wrong));
        assertEquals(401, ex.getCode());
        assertEquals("用户名或密码错误", ex.getMessage());
    }

    @Test
    void shouldRejectDisabledUser() {
        doNothing().when(captchaService).verify("captcha-id", "A2B3");
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser(0));

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(loginDTO()));
        assertEquals(403, ex.getCode());
    }

    @Test
    void shouldRejectUnknownUser() {
        doNothing().when(captchaService).verify("captcha-id", "A2B3");
        when(sysUserMapper.selectOne(any())).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(loginDTO()));
        assertEquals(401, ex.getCode());
    }

    @Test
    void shouldWriteTokenToBlacklistOnLogout() {
        String token = jwtUtil.generateToken(buildUser(1));

        authService.logout(token);

        verify(valueOperations).set(startsWith("auth:blacklist:"), eq("1"), anyLong(),
                eq(TimeUnit.MILLISECONDS));
    }
}
