package com.example.student.service;

import com.example.student.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CaptchaServiceTest {

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private CaptchaService captchaService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        captchaService = new CaptchaService(redisTemplate, 300);
    }

    @Test
    void shouldCreateCaptchaAndStoreCodeInRedis() {
        var captcha = captchaService.create();

        assertTrue(captcha.captchaId().length() > 16);
        assertTrue(captcha.image().startsWith("data:image/png;base64,"));
        assertEquals(300, captcha.expireSeconds());
        verify(valueOperations).set(eq("auth:captcha:" + captcha.captchaId()), anyString(),
                eq(300L), eq(TimeUnit.SECONDS));
    }

    @Test
    void shouldAcceptCaptchaIgnoringCaseAndDeleteIt() {
        when(valueOperations.get("auth:captcha:abc")).thenReturn("A2B3");

        assertDoesNotThrow(() -> captchaService.verify("abc", "a2b3"));
        verify(redisTemplate).delete("auth:captcha:abc");
    }

    @Test
    void shouldRejectWrongCaptcha() {
        when(valueOperations.get("auth:captcha:abc")).thenReturn("A2B3");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> captchaService.verify("abc", "XXXX"));
        assertEquals("验证码错误", ex.getMessage());
    }

    @Test
    void shouldRejectExpiredCaptcha() {
        when(valueOperations.get("auth:captcha:abc")).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> captchaService.verify("abc", "A2B3"));
        assertTrue(ex.getMessage().contains("已过期"));
    }
}
