package com.example.student.security;

import com.example.student.entity.SysUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    private static final String SECRET = "unit-test-secret-key-with-at-least-32-bytes-length";

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, 30);

    private SysUser buildUser() {
        SysUser user = new SysUser();
        user.setId(7L);
        user.setUsername("admin");
        user.setRealName("系统管理员");
        user.setRole("ADMIN");
        return user;
    }

    @Test
    void shouldGenerateAndParseToken() {
        String token = jwtUtil.generateToken(buildUser());
        assertTrue(token.startsWith("eyJ"));

        Claims claims = jwtUtil.parse(token);
        assertEquals("admin", claims.getSubject());
        assertEquals(7L, claims.get("uid", Long.class));
        assertEquals("ADMIN", claims.get("role", String.class));
        assertEquals("系统管理员", claims.get("realName", String.class));
    }

    @Test
    void shouldExposeRemainingAndExpiration() {
        String token = jwtUtil.generateToken(buildUser());
        assertTrue(jwtUtil.getRemainingMillis(token) > 0);
        assertEquals(30 * 60, jwtUtil.getExpirationSeconds());
        assertEquals("admin", jwtUtil.getUsername(token));
        assertEquals(7L, jwtUtil.getUserId(token));
    }

    @Test
    void shouldRejectTokenSignedWithAnotherKey() {
        JwtUtil another = new JwtUtil("another-secret-key-with-at-least-32-bytes-length!!", 30);
        String token = another.generateToken(buildUser());
        assertThrows(JwtException.class, () -> jwtUtil.parse(token));
    }
}
