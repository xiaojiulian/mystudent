package com.example.student.support;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 测试替身：用内存 Map 模拟验证码 / 令牌黑名单 / 登录风控所需的 Redis 操作，
 * 使集成测试无需外部 Redis 也能覆盖鉴权链路（验证码固定返回 {@link #CAPTCHA_CODE}）。
 * <p>
 * 本替身<b>带真实 TTL 语义</b>（写入时记录绝对过期时刻，读取时按当前时刻判定是否过期），
 * 并提供 {@link #advance(Duration)} / {@link #evictMatching(String)} 两个测试专用辅助，
 * 用于模拟「锁定 10 分钟到期」这类时间推移场景。
 */
public final class InMemoryRedis {

    public static final String CAPTCHA_CODE = "ABCD";
    private static final String CAPTCHA_PREFIX = "auth:captcha:";

    /** 当前替身的状态（每次 {@link #configure} 重建，天然隔离用例）。 */
    private static final AtomicLong SKEW_MILLIS = new AtomicLong();
    private static volatile Map<String, String> store = new ConcurrentHashMap<>();
    private static volatile Map<String, Long> expireAt = new ConcurrentHashMap<>();

    private InMemoryRedis() {
    }

    public static StringRedisTemplate stub() {
        StringRedisTemplate template = mock(StringRedisTemplate.class);
        configure(template);
        return template;
    }

    /**
     * 为（可能是 @MockBean 注入的）模板装配状态化行为。
     */
    @SuppressWarnings("unchecked")
    public static void configure(StringRedisTemplate redisTemplate) {
        ValueOperations<String, String> values = mock(ValueOperations.class);
        store = new ConcurrentHashMap<>();
        expireAt = new ConcurrentHashMap<>();
        SKEW_MILLIS.set(0);

        when(redisTemplate.opsForValue()).thenReturn(values);
        when(values.get(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            String value = readOrEvict(key);
            if (value == null && key.startsWith(CAPTCHA_PREFIX)) {
                return CAPTCHA_CODE;
            }
            return value;
        });
        doAnswer(invocation -> {
            put(invocation.getArgument(0), invocation.getArgument(1),
                    TimeUnit.SECONDS.toMillis(invocation.getArgument(2)));
            return null;
        }).when(values).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));
        doAnswer(invocation -> {
            put(invocation.getArgument(0), invocation.getArgument(1),
                    ((Duration) invocation.getArgument(2)).toMillis());
            return null;
        }).when(values).set(anyString(), anyString(), any(Duration.class));
        // 原子自增：与真实 Redis INCR 同语义（保留既有 TTL，不因自增而刷新）
        when(values.increment(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            synchronized (InMemoryRedis.class) {
                int current = parse(readOrEvict(key));
                long next = current + 1L;
                store.put(key, String.valueOf(next));
                return next;
            }
        });
        when(redisTemplate.expire(anyString(), anyLong(), any(TimeUnit.class))).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            if (readOrEvict(key) == null) {
                return false;
            }
            TimeUnit unit = invocation.getArgument(2);
            expireAt.put(key, now() + unit.toMillis(invocation.<Long>getArgument(1)));
            return true;
        });
        when(redisTemplate.hasKey(anyString()))
                .thenAnswer(invocation -> readOrEvict(invocation.getArgument(0)) != null);
        when(redisTemplate.delete(anyString())).thenAnswer(invocation ->
                remove(invocation.<String>getArgument(0)) != null);
        when(redisTemplate.getExpire(anyString(), any(TimeUnit.class))).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            if (readOrEvict(key) == null) {
                return -2L;
            }
            Long at = expireAt.get(key);
            if (at == null) {
                return -1L;
            }
            return Math.max(0L, (at - now()) / 1000L);
        });
    }

    // ------------------------------------------------------- 测试专用时间控制

    /**
     * 把替身内的虚拟时钟向前推进指定时长，使带 TTL 的 key 按真实语义到期。
     */
    public static void advance(Duration duration) {
        SKEW_MILLIS.addAndGet(duration.toMillis());
    }

    /**
     * 立即删除指定前缀的所有 key（等价于这批 key 全部到期）。
     */
    public static void evictMatching(String prefix) {
        for (Iterator<String> it = store.keySet().iterator(); it.hasNext(); ) {
            String key = it.next();
            if (key.startsWith(prefix)) {
                store.remove(key);
                expireAt.remove(key);
            }
        }
    }

    // --------------------------------------------------------------- internals

    private static long now() {
        return System.currentTimeMillis() + SKEW_MILLIS.get();
    }

    private static void put(String key, String value, long ttlMillis) {
        store.put(key, value);
        if (ttlMillis > 0) {
            expireAt.put(key, now() + ttlMillis);
        } else {
            expireAt.remove(key);
        }
    }

    /** 解析计数（非法/缺失视为 0），与真实 Redis INCR 对缺失 key 从 0 起算的语义对齐。 */
    private static int parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String remove(String key) {
        expireAt.remove(key);
        return store.remove(key);
    }

    /** 读取前先判定是否过期：过期即视为不存在并移除。 */
    private static String readOrEvict(String key) {
        Long at = expireAt.get(key);
        if (at != null && at <= now()) {
            remove(key);
            return null;
        }
        return store.get(key);
    }
}
