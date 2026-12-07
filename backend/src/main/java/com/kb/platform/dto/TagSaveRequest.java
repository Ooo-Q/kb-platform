package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新建标签。
 */
@Data
@Schema(description = "标签保存请求")
public class TagSaveRequest {

    @Schema(description = "标签名", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "标签名不能为空")
    @Size(max = 50, message = "标签名最长 50 个字符")
    private String name;
}
