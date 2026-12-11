package com.example.student.security;

import com.example.student.entity.SysUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.TimeUnit;

/**
 * JWT 签发与解析（jjwt 0.12.x，HS256）。
 */
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expirationMillis;

    public JwtUtil(@Value("${app.jwt.secret}") String secret,
                   @Value("${app.jwt.expiration-minutes}") long expirationMinutes) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMillis = TimeUnit.MINUTES.toMillis(expirationMinutes);
    }

    public String generateToken(SysUser user) {
        Date now = new Date();
        JwtBuilder builder = Jwts.builder()
                .subject(user.getUsername())
                .claim("uid", user.getId())
                .claim("role", user.getRole())
                .claim("realName", user.getRealName())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMillis));
        Long refId = refIdOf(user);
        if (refId != null) {
            builder.claim("refId", refId);
        }
        return builder.signWith(key).compact();
    }

    /**
     * 账号绑定的档案 id：教师取 teacherId，学生取 studentId，管理员为空。
     */
    public static Long refIdOf(SysUser user) {
        if (UserContext.TEACHER.equals(user.getRole())) {
            return user.getTeacherId();
        }
        if (UserContext.STUDENT.equals(user.getRole())) {
            return user.getStudentId();
        }
        return null;
    }

    public Claims parse(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String getUsername(String token) {
        return parse(token).getSubject();
    }

    public Long getUserId(String token) {
        return parse(token).get("uid", Long.class);
    }

    public long getRemainingMillis(String token) {
        Date expiration = parse(token).getExpiration();
        return Math.max(0, expiration.getTime() - System.currentTimeMillis());
    }

    public long getExpirationSeconds() {
        return TimeUnit.MILLISECONDS.toSeconds(expirationMillis);
    }
}
