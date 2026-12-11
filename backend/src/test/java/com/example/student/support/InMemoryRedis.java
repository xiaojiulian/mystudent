package com.example.student.support;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 测试替身：用内存 Map 模拟验证码 / 令牌黑名单所需的 Redis 操作，
 * 使集成测试无需外部 Redis 也能覆盖鉴权链路（验证码固定返回 {@link #CAPTCHA_CODE}）。
 */
public final class InMemoryRedis {

    public static final String CAPTCHA_CODE = "ABCD";
    private static final String CAPTCHA_PREFIX = "auth:captcha:";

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
        Map<String, String> store = new ConcurrentHashMap<>();

        when(redisTemplate.opsForValue()).thenReturn(values);
        when(values.get(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            String value = store.get(key);
            if (value == null && key.startsWith(CAPTCHA_PREFIX)) {
                return CAPTCHA_CODE;
            }
            return value;
        });
        doAnswer(invocation -> {
            store.put(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(values).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));
        doAnswer(invocation -> {
            store.put(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(values).set(anyString(), anyString(), any(Duration.class));
        when(redisTemplate.hasKey(anyString()))
                .thenAnswer(invocation -> store.containsKey(invocation.<String>getArgument(0)));
        when(redisTemplate.delete(anyString())).thenAnswer(invocation ->
                store.remove(invocation.<String>getArgument(0)) != null);
    }
}
