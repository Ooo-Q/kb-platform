package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新建 / 编辑知识库。
 */
@Data
@Schema(description = "知识库保存请求")
public class KbSaveRequest {

    @Schema(description = "知识库名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "知识库名称不能为空")
    @Size(max = 100, message = "名称最长 100 个字符")
    private String name;

    @Schema(description = "描述，可空")
    @Size(max = 500, message = "描述最长 500 个字符")
    private String description;

    @Schema(description = "0=私有 1=公开，默认 1")
    @Min(value = 0, message = "isPublic 只能是 0 或 1")
    @Max(value = 1, message = "isPublic 只能是 0 或 1")
    private Integer isPublic;
}
