package com.kb.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 知识库内文档数量（批量统计用）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class KbDocCount {

    private Long kbId;

    private Long cnt;
}
