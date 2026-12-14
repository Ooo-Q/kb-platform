package com.kb.platform.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 智能助手历史记录项。
 */
@Data
@Schema(description = "智能助手对话记录")
public class AgentRecordVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String question;

    private String answer;

    /** 工具调用列表：[{name, result}] */
    private List<Map<String, String>> tools;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
