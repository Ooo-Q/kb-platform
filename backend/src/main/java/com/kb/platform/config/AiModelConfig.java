package com.kb.platform.config;

import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * 对话模型 Bean：DeepSeek（OpenAI 兼容协议），供 RAG 问答和 Agent 工具调用共用。
 */
@Slf4j
@Configuration
public class AiModelConfig {

    @Bean
    public StreamingChatModel streamingChatModel(ChatProperties properties) {
        if (!StringUtils.hasText(properties.getApiKey())) {
            log.warn("未配置 DEEPSEEK_API_KEY，AI 问答与 Agent 将不可用");
        }
        return OpenAiStreamingChatModel.builder()
                .baseUrl(properties.getBaseUrl())
                .apiKey(properties.getApiKey())
                .modelName(properties.getModel())
                .temperature(properties.getTemperature())
                .maxTokens(properties.getMaxTokens())
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .build();
    }
}
