package com.kb.platform.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库信息。
 */
@Data
@Schema(description = "知识库信息")
public class KbVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    private String description;

    private Long ownerId;

    @Schema(description = "创建者昵称")
    private String ownerName;

    @Schema(description = "0=私有 1=公开")
    private Integer isPublic;

    @Schema(description = "文档数量")
    private Long docCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
