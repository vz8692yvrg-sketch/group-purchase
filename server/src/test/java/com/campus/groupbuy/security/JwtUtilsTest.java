package com.campus.groupbuy.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("JWT 签发与校验")
class JwtUtilsTest {

    private JwtUtils jwtUtils;

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils("group-purchase-jwt-secret-key-2026-for-junit-test", 120, 7);
    }

    @Test
    @DisplayName("签发的 accessToken 可解析出用户与角色")
    void createAndParse() {
        String token = jwtUtils.createAccessToken(4L, "user03", List.of("RESIDENT"));
        Claims claims = jwtUtils.parse(token);
        assertEquals("4", claims.getSubject());
        assertEquals("user03", claims.get("username"));
        assertEquals("access", claims.get("type"));
    }

    @Test
    @DisplayName("refreshToken 类型正确")
    void refreshType() {
        String token = jwtUtils.createRefreshToken(1L, "admin", List.of("ADMIN"));
        assertEquals("refresh", jwtUtils.parse(token).get("type"));
    }

    @Test
    @DisplayName("被篡改的 token 解析失败")
    void tamperedToken() {
        String token = jwtUtils.createAccessToken(4L, "user03", List.of("RESIDENT"));
        String bad = token.substring(0, token.length() - 4) + "abcd";
        assertNotNull(token);
        assertThrows(Exception.class, () -> jwtUtils.parse(bad));
    }
}
