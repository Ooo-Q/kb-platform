package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 给用户分配角色（全量替换）。
 */
@Data
@Schema(description = "分配角色请求")
public class AssignRolesRequest {

    @Schema(description = "角色 id 列表", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "至少选择一个角色")
    private List<Long> roleIds;
}
