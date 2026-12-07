package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.RoleSaveRequest;
import com.kb.platform.dto.RoleVO;
import com.kb.platform.service.AdminRoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色管理接口（仅 ADMIN 可访问）。
 */
@Tag(name = "角色管理（ADMIN）")
@RestController
@RequestMapping("/api/admin/roles")
@RequiredArgsConstructor
public class AdminRoleController {

    private final AdminRoleService adminRoleService;

    @Operation(summary = "角色列表")
    @GetMapping
    public Result<List<RoleVO>> list() {
        return Result.ok(adminRoleService.list());
    }

    @Operation(summary = "新增角色")
    @PostMapping
    public Result<RoleVO> create(@Valid @RequestBody RoleSaveRequest request) {
        return Result.ok("新增成功", adminRoleService.create(request));
    }

    @Operation(summary = "编辑角色", description = "内置角色 ADMIN/USER 不允许修改编码")
    @PutMapping("/{id}")
    public Result<RoleVO> update(@PathVariable Long id, @Valid @RequestBody RoleSaveRequest request) {
        return Result.ok("保存成功", adminRoleService.update(id, request));
    }

    @Operation(summary = "删除角色", description = "内置角色或仍有用户使用的角色不允许删除")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        adminRoleService.delete(id);
        return Result.ok("删除成功", null);
    }
}
