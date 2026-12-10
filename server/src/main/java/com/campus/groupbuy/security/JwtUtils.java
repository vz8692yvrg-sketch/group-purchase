package com.campus.groupbuy.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * JWT 签发与解析（HS256）
 */
@Slf4j
@Component
public class JwtUtils {

    private final SecretKey key;
    private final long accessTtlSeconds;
    private final long refreshTtlSeconds;

    public JwtUtils(@Value("${app.jwt.secret:}") String secret,
                    @Value("${app.jwt.access-ttl-minutes:120}") long accessTtlMinutes,
                    @Value("${app.jwt.refresh-ttl-days:7}") long refreshTtlDays) {
        String effective = resolveSecret(secret);
        this.key = Keys.hmacShaKeyFor(effective.getBytes(StandardCharsets.UTF_8));
        this.accessTtlSeconds = accessTtlMinutes * 60;
        this.refreshTtlSeconds = refreshTtlDays * 24 * 3600;
    }

    /** 密钥必须 ≥32 字节（HS256 要求）；未注入时生成临时密钥，宁可重启失效也不能硬编码入库 */
    private String resolveSecret(String secret) {
        if (secret != null && !secret.isBlank()) {
            if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
                throw new IllegalStateException("JWT_SECRET 长度不足 32 字节，HS256 无法使用");
            }
            return secret;
        }
        log.warn("未配置 JWT_SECRET，已生成本次启动的临时密钥（重启后所有 token 失效），仅适用于本机演示");
        return UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
    }

    public String createAccessToken(Long userId, String username, List<String> roles) {
        return build(userId, username, roles, accessTtlSeconds, "access");
    }

    public String createRefreshToken(Long userId, String username, List<String> roles) {
        return build(userId, username, roles, refreshTtlSeconds, "refresh");
    }

    private String build(Long userId, String username, List<String> roles, long ttlSeconds, String type) {
        Date now = new Date();
        Date exp = new Date(now.getTime() + ttlSeconds * 1000);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("roles", roles)
                .claim("type", type)
                .issuedAt(now)
                .expiration(exp)
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}
