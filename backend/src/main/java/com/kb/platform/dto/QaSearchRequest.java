package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 向量检索请求（MCP / 外部集成用）。
 */
@Data
@Schema(description = "向量检索请求")
public class QaSearchRequest {

    @Schema(description = "检索内容", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "检索内容不能为空")
    @Size(max = 500, message = "检索内容最长 500 个字符")
    private String query;

    @Schema(description = "限定知识库 id，可空表示全库")
    private Long kbId;

    @Schema(description = "返回条数，默认取配置的 top-k（5），最大 20")
    @Min(value = 1, message = "topK 最小为 1")
    @Max(value = 20, message = "topK 最大为 20")
    private Integer topK;
}
