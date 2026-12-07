package com.kb.platform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 对话模型配置：app.chat.*（DeepSeek，OpenAI 兼容协议）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.chat")
public class ChatProperties {

    private String baseUrl = "https://api.deepseek.com/v1";

    private String apiKey;

    private String model = "deepseek-chat";

    private Double temperature = 0.3;

    private Integer maxTokens = 1024;

    /** 单次请求超时（秒） */
    private Integer timeoutSeconds = 180;
}
