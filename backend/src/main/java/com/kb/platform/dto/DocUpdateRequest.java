package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 编辑文档：标题 / 分类 / 标签。
 */
@Data
@Schema(description = "文档编辑请求")
public class DocUpdateRequest {

    @Schema(description = "标题", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题最长 200 个字符")
    private String title;

    @Schema(description = "分类 id，可空")
    private Long categoryId;

    @Schema(description = "标签 id 列表，传空数组表示清空标签")
    private List<Long> tagIds;
}
