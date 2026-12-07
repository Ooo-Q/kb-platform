package com.kb.platform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Milvus 配置：app.milvus.*（走 Milvus RESTful API）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.milvus")
public class MilvusProperties {

    private String baseUrl = "http://localhost:19530";

    private String collection = "kb_chunks";

    private int dimension = 1024;
}
