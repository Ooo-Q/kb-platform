package com.kb.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.config.EmbeddingProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 向量化：调用硅基流动 BGE-M3（OpenAI 兼容的 /embeddings 接口）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmbeddingClient {

    private final EmbeddingProperties properties;
    private final ObjectMapper objectMapper;

    private RestClient restClient;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(120));
        this.restClient = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(factory)
                .build();
        if (!StringUtils.hasText(properties.getApiKey())) {
            log.warn("未配置 SILICONFLOW_API_KEY，文档向量化会失败");
        }
    }

    /**
     * 单条文本向量化。
     */
    public float[] embed(String text) {
        float[][] result = embedBatch(List.of(text));
        return result.length > 0 ? result[0] : new float[properties.getDimension()];
    }

    /**
     * 批量向量化，返回顺序与入参一致。
     */
    public float[][] embedBatch(List<String> texts) {
        if (texts.isEmpty()) {
            return new float[0][];
        }
        if (!StringUtils.hasText(properties.getApiKey())) {
            throw new BusinessException(ResultCode.SERVER_ERROR, "未配置 SILICONFLOW_API_KEY，无法向量化");
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.getModel());
        body.put("input", texts);

        String json;
        try {
            json = restClient.post()
                    .uri("/embeddings")
                    .header("Authorization", "Bearer " + properties.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(body))
                    .retrieve()
                    .body(String.class);
        } catch (Exception e) {
            log.error("调用向量模型失败", e);
            throw new BusinessException(ResultCode.SERVER_ERROR, "调用向量模型失败: " + e.getMessage());
        }

        try {
            EmbeddingResponse response = objectMapper.readValue(json, EmbeddingResponse.class);
            if (response.data() == null || response.data().isEmpty()) {
                throw new BusinessException(ResultCode.SERVER_ERROR, "向量模型返回为空");
            }
            List<Item> items = new ArrayList<>(response.data());
            items.sort(Comparator.comparing(item -> item.index() == null ? 0 : item.index()));

            float[][] vectors = new float[items.size()][];
            for (int i = 0; i < items.size(); i++) {
                List<Double> values = items.get(i).embedding();
                float[] vector = new float[values.size()];
                for (int j = 0; j < values.size(); j++) {
                    vector[j] = values.get(j).floatValue();
                }
                vectors[i] = vector;
            }
            return vectors;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析向量模型响应失败: {}", json == null ? "" : json.substring(0, Math.min(200, json.length())));
            throw new BusinessException(ResultCode.SERVER_ERROR, "解析向量模型响应失败");
        }
    }

    public record EmbeddingResponse(String model, List<Item> data) {
    }

    public record Item(Integer index, List<Double> embedding) {
    }
}
