package com.example.student.service;

import com.example.student.dto.MiniLoginDTO;
import com.example.student.entity.SysUser;
import com.example.student.exception.BusinessException;
import com.example.student.mapper.SysUserMapper;
import com.example.student.security.JwtUtil;
import com.example.student.support.InMemoryRedis;
import com.example.student.vo.LoginVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 小程序登录 + 风控单元测试（AC-1 / AC-2 / AC-3 的核心分支）。
 * Redis 使用 {@link InMemoryRedis} 替身（含真实 TTL 语义），可模拟锁定到期。
 */
class MiniAuthServiceTest {

    private static final String FAIL_PREFIX = "auth:miniapp:fail:";
    private static final String LOCK_PREFIX = "auth:miniapp:lock:";
    private static final String USERNAME = "student01";
    private static final String RAW_PASSWORD = "Student@12345";

    private SysUserMapper sysUserMapper;
    private StringRedisTemplate redisTemplate;
    private PasswordEncoder passwordEncoder;
    private MiniAuthService miniAuthService;

    @BeforeEach
    void setUp() {
        sysUserMapper = mock(SysUserMapper.class);
        redisTemplate = InMemoryRedis.stub();
        passwordEncoder = new BCryptPasswordEncoder();
        JwtUtil jwtUtil = new JwtUtil("unit-test-secret-key-with-at-least-32-bytes-length", 30);
        miniAuthService = new MiniAuthService(sysUserMapper, passwordEncoder, jwtUtil, redisTemplate, 5, 10, 10);
    }

    private SysUser buildUser(String role, Integer status, Long studentId) {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername(USERNAME);
        user.setPassword(passwordEncoder.encode(RAW_PASSWORD));
        user.setRealName("王浩然");
        user.setRole(role);
        user.setStatus(status);
        user.setStudentId(studentId);
        return user;
    }

    private MiniLoginDTO wrongPassword() {
        return new MiniLoginDTO(USERNAME, "Wrong@12345");
    }

    // ------------------------------------------------------------------ 成功路径

    @Test
    void shouldLoginAndClearFailureCounter() {
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser("STUDENT", 1, 9L));
        redisTemplate.opsForValue().set(FAIL_PREFIX + USERNAME, "3", 600, TimeUnit.SECONDS);

        LoginVO result = miniAuthService.login(new MiniLoginDTO(USERNAME, RAW_PASSWORD));

        assertFalse(result.token().isBlank());
        assertEquals("Bearer", result.tokenType());
        assertTrue(result.expiresIn() > 0);
        assertEquals("STUDENT", result.user().role());
        assertEquals(9L, result.user().refId());
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(FAIL_PREFIX + USERNAME)),
                "登录成功后失败计数应清零");
    }

    @Test
    void shouldLoginEvenWhenStudentProfileNotBound() {
        // 小程序登录不因未绑定学生档案拒绝：否则拿不到 token，课表接口无法给出明确提示
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser("STUDENT", 1, null));

        LoginVO result = miniAuthService.login(new MiniLoginDTO(USERNAME, RAW_PASSWORD));

        assertFalse(result.token().isBlank());
        assertNull(result.user().refId());
    }

    // ------------------------------------------------------------------ 风控

    @Test
    void shouldCountFailureWithWindowTtl() {
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser("STUDENT", 1, 9L));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> miniAuthService.login(wrongPassword()));

        assertEquals(401, ex.getCode());
        assertEquals("用户名或密码错误", ex.getMessage());
        assertEquals("1", redisTemplate.opsForValue().get(FAIL_PREFIX + USERNAME));
        long ttl = redisTemplate.getExpire(FAIL_PREFIX + USERNAME, TimeUnit.SECONDS);
        assertTrue(ttl > 590 && ttl <= 600, "失败计数窗口 TTL 应约为 600 秒，实际 " + ttl);
    }

    @Test
    void shouldLockOnFifthFailureAndRejectSixth() {
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser("STUDENT", 1, 9L));

        for (int i = 0; i < 4; i++) {
            assertEquals(401, assertThrows(BusinessException.class,
                    () -> miniAuthService.login(wrongPassword())).getCode());
        }
        // 第 5 次失败：达到阈值，写入锁定标记
        assertEquals(401, assertThrows(BusinessException.class,
                () -> miniAuthService.login(wrongPassword())).getCode());
        assertEquals(Boolean.TRUE, redisTemplate.hasKey(LOCK_PREFIX + USERNAME));
        long lockTtl = redisTemplate.getExpire(LOCK_PREFIX + USERNAME, TimeUnit.SECONDS);
        assertTrue(lockTtl > 590 && lockTtl <= 600, "锁定时长应约为 600 秒，实际 " + lockTtl);

        // 第 6 次：锁定期间一律拒绝（含正确密码），且不再查询用户
        BusinessException locked = assertThrows(BusinessException.class,
                () -> miniAuthService.login(new MiniLoginDTO(USERNAME, RAW_PASSWORD)));
        assertEquals(429, locked.getCode());
        assertTrue(locked.getMessage().contains("已锁定"), locked.getMessage());
        assertTrue(locked.getMessage().matches(".*请 \\d+ 分钟后重试"), locked.getMessage());
    }

    @Test
    void shouldShortCircuitWhenLockedWithoutCheckingPassword() {
        redisTemplate.opsForValue().set(LOCK_PREFIX + USERNAME, "1", 600, TimeUnit.SECONDS);
        InMemoryRedis.advance(Duration.ofMinutes(5));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> miniAuthService.login(new MiniLoginDTO(USERNAME, RAW_PASSWORD)));

        assertEquals(429, ex.getCode());
        assertTrue(ex.getMessage().contains("请 5 分钟后重试"), ex.getMessage());
        verify(sysUserMapper, never()).selectOne(any());
    }

    /**
     * 并发失败计数必须原子累加：get + set 的「读-改-写」会相互覆盖，
     * 导致 5 次并发失败不触发锁定（实测 34% 轮次未锁定）。
     * 5 个线程同批失败后，计数必须恰好为 5 且锁定标记必须写入（确定性断言）。
     */
    @Test
    void shouldNotLoseFailuresUnderConcurrency() throws Exception {
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser("STUDENT", 1, 9L));

        int threads = 5;
        CyclicBarrier barrier = new CyclicBarrier(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                barrier.await();
                try {
                    miniAuthService.login(wrongPassword());
                } catch (BusinessException expected) {
                    // 预期 401（或锁定后 429）
                }
                return null;
            }));
        }
        for (Future<?> future : futures) {
            future.get();
        }
        pool.shutdown();

        assertEquals(String.valueOf(threads), redisTemplate.opsForValue().get(FAIL_PREFIX + USERNAME),
                "并发失败不得丢失计数");
        assertEquals(Boolean.TRUE, redisTemplate.hasKey(LOCK_PREFIX + USERNAME),
                "5 次并发失败必须触发锁定");
    }

    @Test
    void shouldAllowLoginAgainAfterLockExpires() {
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser("STUDENT", 1, 9L));

        for (int i = 0; i < 5; i++) {
            assertThrows(BusinessException.class, () -> miniAuthService.login(wrongPassword()));
        }
        assertEquals(429, assertThrows(BusinessException.class,
                () -> miniAuthService.login(new MiniLoginDTO(USERNAME, RAW_PASSWORD))).getCode());

        // 10 分钟锁定（+ 窗口）到期后：可重新登录，失败计数清零
        InMemoryRedis.advance(Duration.ofMinutes(11));

        LoginVO result = miniAuthService.login(new MiniLoginDTO(USERNAME, RAW_PASSWORD));
        assertFalse(result.token().isBlank());
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(FAIL_PREFIX + USERNAME)));
    }

    // ------------------------------------------------------------------ 拒绝路径（不计失败）

    @Test
    void shouldRejectNonStudentRoleWithoutCountingFailure() {
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser("TEACHER", 1, null));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> miniAuthService.login(new MiniLoginDTO(USERNAME, RAW_PASSWORD)));

        assertEquals(403, ex.getCode());
        assertTrue(ex.getMessage().contains("仅面向学生账号"), ex.getMessage());
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(FAIL_PREFIX + USERNAME)),
                "用错通道不应计入登录失败");
    }

    @Test
    void shouldRejectDisabledUserWithoutCountingFailure() {
        when(sysUserMapper.selectOne(any())).thenReturn(buildUser("STUDENT", 0, 9L));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> miniAuthService.login(new MiniLoginDTO(USERNAME, RAW_PASSWORD)));

        assertEquals(403, ex.getCode());
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(FAIL_PREFIX + USERNAME)));
    }

    @Test
    void shouldRejectUnknownUserWithSameMessageAsWrongPassword() {
        when(sysUserMapper.selectOne(any())).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> miniAuthService.login(wrongPassword()));

        assertEquals(401, ex.getCode());
        assertEquals("用户名或密码错误", ex.getMessage());
    }
}
