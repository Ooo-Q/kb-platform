package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 引用出处：文档 id + 标题 + 片段摘要。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "引用出处")
public class QaRefVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long docId;

    private String title;

    private String snippet;
}
