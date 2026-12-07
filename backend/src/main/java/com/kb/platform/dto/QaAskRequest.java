package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提问请求。
 */
@Data
@Schema(description = "提问请求")
public class QaAskRequest {

    @Schema(description = "问题", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "问题不能为空")
    @Size(max = 1000, message = "问题最长 1000 个字符")
    private String question;

    @Schema(description = "限定知识库 id，可空表示全库检索")
    private Long kbId;
}
