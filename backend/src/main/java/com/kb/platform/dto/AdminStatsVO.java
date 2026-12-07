package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 管理后台数据概览。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "数据概览")
public class AdminStatsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "用户总数")
    private long userCount;

    @Schema(description = "知识库总数")
    private long kbCount;

    @Schema(description = "文档总数")
    private long docCount;

    @Schema(description = "问答记录总数")
    private long qaCount;
}
