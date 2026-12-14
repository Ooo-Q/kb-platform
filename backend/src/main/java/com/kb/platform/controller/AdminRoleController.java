package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.RoleVO;
import com.kb.platform.service.AdminRoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色查询接口（仅 ADMIN）。
 * <p>系统固定 ADMIN / USER 两种角色，不提供增删改，只用于用户管理里的"分配角色"。</p>
 */
@Tag(name = "角色（ADMIN）")
@RestController
@RequestMapping("/api/admin/roles")
@RequiredArgsConstructor
public class AdminRoleController {

    private final AdminRoleService adminRoleService;

    @Operation(summary = "角色列表", description = "固定返回 ADMIN / USER")
    @GetMapping
    public Result<List<RoleVO>> list() {
        return Result.ok(adminRoleService.list());
    }
}
