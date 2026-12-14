package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 管理后台数据概览。
 */
@Data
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

    @Schema(description = "处理中的文档数")
    private long processingDocs;

    @Schema(description = "处理失败的文档数")
    private long failedDocs;

    @Schema(description = "最近上传的文档")
    private List<RecentDocVO> recentDocs;

    @Schema(description = "最近注册的用户")
    private List<RecentUserVO> recentUsers;
}
