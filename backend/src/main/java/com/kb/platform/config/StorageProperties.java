package com.kb.platform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 对象存储配置：app.storage.*。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    /** S3 端点，本机是 docker 里的对象存储（宿主机 9100） */
    private String endpoint = "http://localhost:9100";

    private String accessKey = "minioadmin";

    private String secretKey = "minioadmin";

    private String bucket = "kb-docs";

    /** 预签名下载链接有效期（分钟） */
    private int presignedExpireMinutes = 60;
}
