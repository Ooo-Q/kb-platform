package com.kb.platform.security;

import com.kb.platform.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JWT 签发与校验单元测试。
 */
class JwtTokenProviderTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef";

    private JwtTokenProvider provider(long expirationHours) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(SECRET);
        properties.setExpirationHours(expirationHours);
        JwtTokenProvider provider = new JwtTokenProvider(properties);
        provider.init();
        return provider;
    }

    @Test
    @DisplayName("签发的 token 能解析出 uid 与 roles")
    void createAndParse() {
        JwtTokenProvider provider = provider(24);
        String token = provider.createToken(7L, "admin", List.of("ADMIN", "USER"));
        Claims claims = provider.parseToken(token);

        assertEquals("admin", claims.getSubject());
        assertEquals(7L, ((Number) claims.get("uid")).longValue());
        assertEquals(List.of("ADMIN", "USER"), claims.get("roles"));
        assertTrue(claims.getExpiration().after(claims.getIssuedAt()));
    }

    @Test
    @DisplayName("过期 token 解析抛 JwtException")
    void expiredToken() {
        String expired = provider(-1).createToken(1L, "admin", List.of("ADMIN"));
        assertThrows(JwtException.class, () -> provider(24).parseToken(expired));
    }

    @Test
    @DisplayName("签名被篡改的 token 解析失败")
    void tamperedToken() {
        JwtTokenProvider provider = provider(24);
        String token = provider.createToken(1L, "admin", List.of("ADMIN"));
        String tampered = token.substring(0, token.length() - 3) + "abc";
        assertThrows(JwtException.class, () -> provider.parseToken(tampered));
    }

    @Test
    @DisplayName("密钥不足 32 字节直接启动失败")
    void shortSecretRejected() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("too-short");
        JwtTokenProvider provider = new JwtTokenProvider(properties);
        assertThrows(IllegalStateException.class, provider::init);
    }
}
