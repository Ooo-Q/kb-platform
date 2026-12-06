package com.kb.platform;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

/**
 * kb-platform 企业知识库平台启动类。
 */
@Slf4j
@SpringBootApplication
public class KbPlatformApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(KbPlatformApplication.class, args);
        Environment env = context.getEnvironment();
        String port = env.getProperty("server.port", "8080");
        String profiles = String.join(",", env.getActiveProfiles());
        log.info("kb-platform 启动成功 -> http://localhost:{}/health", port);
        log.info("接口文档        -> http://localhost:{}/doc.html", port);
        log.info("当前环境        -> {}", profiles.isEmpty() ? "default" : profiles);
    }
}
