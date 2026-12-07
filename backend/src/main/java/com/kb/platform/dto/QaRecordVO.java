package com.kb.platform.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 问答历史项。
 */
@Data
@Schema(description = "问答记录")
public class QaRecordVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long kbId;

    private String question;

    private String answer;

    private List<QaRefVO> refs;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
