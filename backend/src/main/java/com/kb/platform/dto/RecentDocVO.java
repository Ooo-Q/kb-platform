package com.kb.platform.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 最近上传的文档（管理后台概览用）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "最近上传的文档")
public class RecentDocVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String title;

    private String kbName;

    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm")
    private LocalDateTime createTime;
}
