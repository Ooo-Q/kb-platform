package com.kb.platform.service;

import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.config.StorageProperties;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.http.Method;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/**
 * 对象存储（S3 协议）封装：上传、删除、生成预签名下载地址。
 * <p>docker 里的 pgsty/silo 完全兼容 MinIO SDK，所以这里仍用 MinIO 客户端。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MinioStorageService {

    private final StorageProperties properties;

    private MinioClient client;

    @PostConstruct
    public void init() {
        this.client = MinioClient.builder()
                .endpoint(properties.getEndpoint())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
        try {
            boolean exists = client.bucketExists(BucketExistsArgs.builder()
                    .bucket(properties.getBucket()).build());
            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder().bucket(properties.getBucket()).build());
                log.info("对象存储 bucket 已创建: {}", properties.getBucket());
            } else {
                log.info("对象存储就绪: {} / {}", properties.getEndpoint(), properties.getBucket());
            }
        } catch (Exception e) {
            // 启动时对象存储不可用不阻塞应用启动（先保证接口能跑），上传时会再报错
            log.warn("对象存储初始化失败（上传功能暂不可用）: {}", e.getMessage());
        }
    }

    /**
     * 上传文件。
     */
    public void upload(String objectName, InputStream inputStream, long size, String contentType) {
        try {
            client.putObject(PutObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .stream(inputStream, size, -1)
                    .contentType(contentType == null ? "application/octet-stream" : contentType)
                    .build());
        } catch (Exception e) {
            log.error("上传对象失败: object={}", objectName, e);
            throw new BusinessException(ResultCode.SERVER_ERROR, "文件上传失败，请确认对象存储已启动");
        }
    }

    /**
     * 下载文件（调用方负责关闭流）。
     */
    public InputStream download(String objectName) {
        try {
            return client.getObject(GetObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .build());
        } catch (Exception e) {
            log.error("下载对象失败: object={}", objectName, e);
            throw new BusinessException(ResultCode.SERVER_ERROR, "读取文档原文件失败");
        }
    }

    /**
     * 删除文件（不存在时忽略）。
     */
    public void remove(String objectName) {
        try {
            client.removeObject(RemoveObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .build());
        } catch (Exception e) {
            log.warn("删除对象失败（忽略）: object={}, msg={}", objectName, e.getMessage());
        }
    }

    /**
     * 生成预签名下载地址。
     */
    public String presignedGetUrl(String objectName) {
        try {
            return client.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .expiry(properties.getPresignedExpireMinutes(), TimeUnit.MINUTES)
                    .build());
        } catch (Exception e) {
            log.warn("生成下载链接失败: object={}, msg={}", objectName, e.getMessage());
            return null;
        }
    }
}
