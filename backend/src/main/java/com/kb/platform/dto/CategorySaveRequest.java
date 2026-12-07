package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新建 / 编辑分类。
 */
@Data
@Schema(description = "分类保存请求")
public class CategorySaveRequest {

    @Schema(description = "所属知识库 id（编辑时可空）")
    private Long kbId;

    @Schema(description = "分类名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 100, message = "分类名称最长 100 个字符")
    private String name;

    @Schema(description = "父分类 id，0=顶级，默认 0")
    private Long parentId;

    @Schema(description = "排序，越小越前，默认 0")
    private Integer sort;
}
