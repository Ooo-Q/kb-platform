package com.kb.platform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 向量模型配置：app.embedding.*（硅基流动 BGE-M3）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.embedding")
public class EmbeddingProperties {

    private String baseUrl = "https://api.siliconflow.cn/v1";

    private String apiKey;

    private String model = "BAAI/bge-m3";

    private int dimension = 1024;

    /** 一次请求最多嵌入多少条文本 */
    private int batchSize = 16;
}
