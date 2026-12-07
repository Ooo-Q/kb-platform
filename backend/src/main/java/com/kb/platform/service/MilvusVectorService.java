package com.kb.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.config.MilvusProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Milvus 向量库（RESTful API v2）。
 * <p>collection: kb_chunks，字段 id/doc_id/chunk_index/content/vector(1024)，metric=COSINE。</p>
 * <p>向量主键直接用 kb_chunk 的主键，天然一一对应。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MilvusVectorService {

    private final MilvusProperties properties;
    private final ObjectMapper objectMapper;

    private RestClient restClient;
    private volatile boolean collectionReady = false;

    @PostConstruct
    public void init() {
        this.restClient = RestClient.builder().baseUrl(properties.getBaseUrl()).build();
    }

    /** 确保 collection 存在并已加载 */
    public synchronized void ensureCollection() {
        if (collectionReady) {
            return;
        }
        Map<String, Object> has = post("/v2/vectordb/collections/has",
                Map.of("collectionName", properties.getCollection()));
        Object data = has.get("data");
        boolean exists = data instanceof Map<?, ?> map && Boolean.TRUE.equals(map.get("has"));
        if (!exists) {
            post("/v2/vectordb/collections/create", createBody());
            log.info("Milvus collection 已创建: {}", properties.getCollection());
        }
        post("/v2/vectordb/collections/load", Map.of("collectionName", properties.getCollection()));
        collectionReady = true;
    }

    /** 批量插入向量（每批 200 条） */
    public void insert(List<MilvusChunk> chunks) {
        if (chunks.isEmpty()) {
            return;
        }
        ensureCollection();
        int batchSize = 200;
        for (int start = 0; start < chunks.size(); start += batchSize) {
            int end = Math.min(chunks.size(), start + batchSize);
            List<Map<String, Object>> rows = new ArrayList<>(end - start);
            for (MilvusChunk chunk : chunks.subList(start, end)) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", chunk.id());
                row.put("doc_id", chunk.docId());
                row.put("chunk_index", chunk.index());
                row.put("content", truncate(chunk.content(), 2000));
                row.put("vector", chunk.vector());
                rows.add(row);
            }
            post("/v2/vectordb/entities/insert",
                    Map.of("collectionName", properties.getCollection(), "data", rows));
        }
        log.info("Milvus 写入 {} 条向量", chunks.size());
    }

    /** 删除某篇文档的全部向量 */
    public void deleteByDocId(Long docId) {
        try {
            ensureCollection();
            post("/v2/vectordb/entities/delete", Map.of(
                    "collectionName", properties.getCollection(),
                    "filter", "doc_id in [" + docId + "]"));
        } catch (Exception e) {
            log.warn("删除 Milvus 向量失败（忽略）: docId={}, msg={}", docId, e.getMessage());
        }
    }

    private Map<String, Object> createBody() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("autoId", false);
        schema.put("enableDynamicField", false);
        schema.put("fields", List.of(
                Map.of("fieldName", "id", "dataType", "Int64", "isPrimary", true),
                Map.of("fieldName", "doc_id", "dataType", "Int64"),
                Map.of("fieldName", "chunk_index", "dataType", "Int64"),
                Map.of("fieldName", "content", "dataType", "VarChar",
                        "elementTypeParams", Map.of("max_length", "2000")),
                Map.of("fieldName", "vector", "dataType", "FloatVector",
                        "elementTypeParams", Map.of("dim", String.valueOf(properties.getDimension())))
        ));
        Map<String, Object> index = new LinkedHashMap<>();
        index.put("fieldName", "vector");
        index.put("indexName", "vector_idx");
        index.put("metricType", "COSINE");
        index.put("indexType", "AUTOINDEX");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("collectionName", properties.getCollection());
        body.put("schema", schema);
        body.put("indexParams", List.of(index));
        return body;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> post(String path, Map<String, Object> body) {
        String responseJson;
        try {
            responseJson = restClient.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(body))
                    .retrieve()
                    .body(String.class);
        } catch (Exception e) {
            log.error("调用 Milvus 失败: path={}, msg={}", path, e.getMessage());
            throw new BusinessException(ResultCode.SERVER_ERROR, "向量库调用失败: " + e.getMessage());
        }
        try {
            Map<String, Object> response = objectMapper.readValue(responseJson, Map.class);
            Object code = response.get("code");
            if (code instanceof Number number && number.intValue() != 0) {
                throw new BusinessException(ResultCode.SERVER_ERROR,
                        "向量库返回错误: " + response.get("message"));
            }
            return response;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SERVER_ERROR, "解析向量库响应失败");
        }
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    /** 待写入 Milvus 的切片 */
    public record MilvusChunk(long id, long docId, int index, String content, float[] vector) {
    }
}
