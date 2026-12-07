package com.kb.platform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置：app.jwt.secret / app.jwt.expiration-hours。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    /** HS256 密钥，长度必须 >= 32 字节 */
    private String secret;

    /** token 有效期（小时），SPEC 规定 24 小时 */
    private long expirationHours = 24;

    public long getExpirationMillis() {
        return expirationHours * 60L * 60L * 1000L;
    }
}
