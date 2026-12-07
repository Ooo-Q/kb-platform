package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 向量检索命中的片段（MCP search 工具返回）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "检索命中的片段")
public class SearchChunkVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long docId;

    private String title;

    private Integer chunkIndex;

    private String content;

    private Double score;
}
