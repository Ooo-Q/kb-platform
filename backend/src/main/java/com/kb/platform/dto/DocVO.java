package com.kb.platform.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档信息（列表用；详情时额外带 content 与 downloadUrl）。
 */
@Data
@Schema(description = "文档信息")
public class DocVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long kbId;

    @Schema(description = "所属知识库名称")
    private String kbName;

    private Long categoryId;

    private String title;

    private String fileName;

    private Long fileSize;

    private String fileType;

    @Schema(description = "0=处理中 1=已完成 2=失败")
    private Integer status;

    private Integer chunkCount;

    private Long createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private List<String> tags = new ArrayList<>();

    @Schema(description = "纯文本预览（阶段 4 解析后才有）")
    private String content;

    @Schema(description = "预签名下载地址")
    private String downloadUrl;
}
