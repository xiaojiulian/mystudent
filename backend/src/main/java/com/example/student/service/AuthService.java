package com.example.student.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.dto.LoginDTO;
import com.example.student.dto.PasswordDTO;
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
        // 学生 / 教师账号必须已绑定档案，否则无法确定数据范围（Q-1 默认口径）
        if (UserContext.STUDENT.equals(user.getRole()) && user.getStudentId() == null) {
            throw new BusinessException(403, "账号未绑定学生档案，请联系管理员");
        }
        String token = jwtUtil.generateToken(user);
        return LoginVO.of(token, jwtUtil.getExpirationSeconds(), toUserInfo(user));
    }

    /**
     * 修改本人密码（FR-AUTH-06）：校验原密码，成功后旧令牌入黑名单。
     */
    public void changePassword(PasswordDTO dto, String token) {
        UserInfoVO current = currentUser();
        SysUser user = sysUserMapper.selectById(current.id());
        if (user == null) {
            throw new BusinessException(401, "未登录");
        }
        if (!passwordEncoder.matches(dto.oldPassword(), user.getPassword())) {
            throw new BusinessException(400, "原密码不正确");
        }
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setPassword(passwordEncoder.encode(dto.newPassword()));
        sysUserMapper.updateById(update);
        // 使旧令牌立即失效，需重新登录
        logout(token);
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
        return new UserInfoVO(user.getId(), user.getUsername(), user.getRealName(), user.getRole(),
                JwtUtil.refIdOf(user));
    }
}
