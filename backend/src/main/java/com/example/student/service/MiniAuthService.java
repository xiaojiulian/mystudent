package com.example.student.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.student.dto.MiniLoginDTO;
import com.example.student.entity.SysUser;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.SysUserMapper;
import com.example.student.security.JwtUtil;
import com.example.student.security.UserContext;
import com.example.student.vo.LoginVO;
import com.example.student.vo.UserInfoVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 小程序登录（免图形验证码）+ 登录风控。
 * <p>
 * 与 {@link AuthService#login} 的关系：<b>完全独立</b>的一条登录通道，不改动既有 Web 登录的任何行为。
 * 差异点：
 * <ul>
 *   <li>不校验图形验证码，改由「连续失败 N 次锁定」风控兜底；</li>
 *   <li>仅 STUDENT 角色可登录（Web 端为三角色通用）；</li>
 *   <li><b>不</b>因「未绑定学生档案」拒绝登录——否则未绑定档案的账号拿不到 token，
 *       就无法在课表接口上给出「未绑定学生档案」的明确提示。数据范围判定下移到
 *       {@link com.example.student.security.DataScope#currentStudentId()}。</li>
 * </ul>
 * 风控状态全部存 Redis（不新增数据库表），阈值走 {@code app.miniapp.login.*} 配置。
 */
@Service
public class MiniAuthService {

    private static final Logger log = LoggerFactory.getLogger(MiniAuthService.class);

    /** 失败计数 key 前缀（滑动窗口，每次失败刷新 TTL）。 */
    static final String FAIL_PREFIX = "auth:miniapp:fail:";
    /** 锁定标记 key 前缀（固定 TTL，设置后不再刷新）。 */
    static final String LOCK_PREFIX = "auth:miniapp:lock:";

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;

    private final int maxFailures;
    private final long lockSeconds;
    private final long failWindowSeconds;

    public MiniAuthService(SysUserMapper sysUserMapper,
                           PasswordEncoder passwordEncoder,
                           JwtUtil jwtUtil,
                           StringRedisTemplate redisTemplate,
                           @Value("${app.miniapp.login.max-failures:5}") int maxFailures,
                           @Value("${app.miniapp.login.lock-minutes:10}") long lockMinutes,
                           @Value("${app.miniapp.login.fail-window-minutes:10}") long failWindowMinutes) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
        this.maxFailures = maxFailures;
        this.lockSeconds = TimeUnit.MINUTES.toSeconds(lockMinutes);
        this.failWindowSeconds = TimeUnit.MINUTES.toSeconds(failWindowMinutes);
    }

    /**
     * 小程序登录。处理顺序即契约：锁定检查 → 凭据校验 → 账号状态 → 角色门 → 签发。
     */
    public LoginVO login(MiniLoginDTO dto) {
        String username = dto.username().trim();
        String failKey = FAIL_PREFIX + username;
        String lockKey = LOCK_PREFIX + username;

        // 1) 锁定检查：锁定期间一律拒绝（含正确密码），不查询用户、不校验密码
        if (isLocked(lockKey)) {
            throw new BusinessException(429,
                    "登录失败次数过多，账号已锁定，请 " + remainingMinutes(lockKey) + " 分钟后重试");
        }

        // 2) 凭据校验：账号不存在与密码错误同码同文案，避免账号枚举
        SysUser user = sysUserMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, username));
        if (user == null || !passwordEncoder.matches(dto.password(), user.getPassword())) {
            registerFailure(failKey, lockKey);
            throw new BusinessException(401, "用户名或密码错误");
        }

        // 3) 账号状态（不计失败：账号本身没问题，重试没有意义）
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(403, "账号已被禁用，请联系管理员");
        }

        // 4) 角色门（不计失败：用错通道不应把账号锁掉）
        if (!UserContext.STUDENT.equals(user.getRole())) {
            throw new BusinessException(403, "该登录通道仅面向学生账号，请使用 Web 端登录");
        }

        // 5) 成功：清零失败计数与锁定标记，再签发与既有通道同源的 token
        clearFailure(failKey, lockKey);
        String token = jwtUtil.generateToken(user);
        log.info("小程序登录成功 username={}", username);
        return LoginVO.of(token, jwtUtil.getExpirationSeconds(), toUserInfo(user));
    }

    // ------------------------------------------------------------- 风控内部实现

    /**
     * 风控是辅助能力：Redis 抖动时<b>失败开放</b>（放行登录），避免全员无法登录。
     * 降级事实记 WARN，不打印任何凭据。
     */
    private boolean isLocked(String lockKey) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(lockKey));
        } catch (DataAccessException ex) {
            log.warn("登录风控降级：Redis 不可用，跳过锁定检查");
            return false;
        }
    }

    private void registerFailure(String failKey, String lockKey) {
        try {
            // 必须用原子自增：get + set 的「读-改-写」在并发下会相互覆盖、少计失败次数，
            // 使「连续失败 N 次锁定」的阈值可被并发撞库绕过（测试验证节点实测 5 并发请求
            // 有 34% 轮次未触发锁定）。INCR 保证计数不丢失。
            Long count = redisTemplate.opsForValue().increment(failKey);
            // 滑动窗口：每次失败刷新失败计数 TTL（与锁定 key 的固定 TTL 语义相互独立）
            redisTemplate.expire(failKey, failWindowSeconds, TimeUnit.SECONDS);
            if (count != null && count >= maxFailures) {
                redisTemplate.opsForValue().set(lockKey, "1", lockSeconds, TimeUnit.SECONDS);
            }
        } catch (DataAccessException ex) {
            log.warn("登录风控降级：Redis 不可用，本次登录失败未计入");
        }
    }

    private void clearFailure(String failKey, String lockKey) {
        try {
            redisTemplate.delete(failKey);
            redisTemplate.delete(lockKey);
        } catch (DataAccessException ex) {
            log.warn("登录风控降级：Redis 不可用，登录成功但未清除失败计数");
        }
    }

    /** 锁定剩余分钟数（向上取整，至少 1 分钟）。 */
    private long remainingMinutes(String lockKey) {
        Long seconds = null;
        try {
            seconds = redisTemplate.getExpire(lockKey, TimeUnit.SECONDS);
        } catch (DataAccessException ex) {
            log.warn("登录风控降级：Redis 不可用，无法读取锁定剩余时间");
        }
        long effective = (seconds == null || seconds <= 0) ? lockSeconds : seconds;
        return Math.max(1, (effective + 59) / 60);
    }

    private UserInfoVO toUserInfo(SysUser user) {
        return new UserInfoVO(user.getId(), user.getUsername(), user.getRealName(), user.getRole(),
                JwtUtil.refIdOf(user));
    }
}
