package com.kb.platform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * RAG 切片参数：app.rag.*。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.rag")
public class RagProperties {

    /** 每片字数 */
    private int chunkSize = 500;

    /** 相邻切片重叠字数 */
    private int chunkOverlap = 50;

    /** 检索 top-k */
    private int topK = 5;
}
