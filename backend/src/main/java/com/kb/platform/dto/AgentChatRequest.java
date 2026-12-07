package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Agent 对话请求。
 */
@Data
@Schema(description = "Agent 对话请求")
public class AgentChatRequest {

    @Schema(description = "用户消息", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "消息不能为空")
    @Size(max = 1000, message = "消息最长 1000 个字符")
    private String message;
}
