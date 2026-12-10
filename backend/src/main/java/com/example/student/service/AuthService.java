package com.example.student.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.dto.LoginDTO;
import com.example.student.entity.SysUser;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.SysUserMapper;
import com.example.student.security.JwtUtil;
import com.example.student.security.UserContext;
import com.example.student.vo.CaptchaVO;
import com.example.student.vo.LoginVO;
import com.example.student.vo.UserInfoVO;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class AuthService {

    private static final String BLACKLIST_PREFIX = "auth:blacklist:";

    private final CaptchaService captchaService;
    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;

    public AuthService(CaptchaService captchaService,
                       SysUserMapper sysUserMapper,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       StringRedisTemplate redisTemplate) {
        this.captchaService = captchaService;
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
    }

    public CaptchaVO captcha() {
        return captchaService.create();
    }

    public LoginVO login(LoginDTO dto) {
        captchaService.verify(dto.captchaId(), dto.captchaCode());
        SysUser user = sysUserMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, dto.username()));
        if (user == null || !passwordEncoder.matches(dto.password(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(403, "账号已被禁用，请联系管理员");
        }
        String token = jwtUtil.generateToken(user);
        return LoginVO.of(token, jwtUtil.getExpirationSeconds(), toUserInfo(user));
    }

    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        long remaining = jwtUtil.getRemainingMillis(token);
        if (remaining > 0) {
            redisTemplate.opsForValue().set(BLACKLIST_PREFIX + token, "1", remaining, TimeUnit.MILLISECONDS);
        }
    }

    public UserInfoVO currentUser() {
        UserInfoVO current = UserContext.get();
        if (current == null) {
            throw new BusinessException(401, "未登录");
        }
        return current;
    }

    private UserInfoVO toUserInfo(SysUser user) {
        return new UserInfoVO(user.getId(), user.getUsername(), user.getRealName(), user.getRole());
    }
}
