package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.AdminUserVO;
import com.kb.platform.dto.AssignRolesRequest;
import com.kb.platform.dto.PageResult;
import com.kb.platform.dto.UserCreateRequest;
import com.kb.platform.dto.UserStatusRequest;
import com.kb.platform.dto.UserUpdateRequest;
import com.kb.platform.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户管理接口（仅 ADMIN 可访问，见 SecurityConfig）。
 */
@Tag(name = "用户管理（ADMIN）")
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@Validated
public class AdminUserController {

    private final AdminUserService adminUserService;

    @Operation(summary = "用户分页列表", description = "支持按用户名/昵称模糊搜索")
    @GetMapping
    public Result<PageResult<AdminUserVO>> list(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum 最小为 1") long pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize 最小为 1")
            @Max(value = 100, message = "pageSize 最大为 100") long pageSize,
            @RequestParam(required = false) String keyword) {
        return Result.ok(adminUserService.list(pageNum, pageSize, keyword));
    }

    @Operation(summary = "新增用户")
    @PostMapping
    public Result<AdminUserVO> create(@Valid @RequestBody UserCreateRequest request) {
        return Result.ok("新增成功", adminUserService.create(request));
    }

    @Operation(summary = "编辑用户", description = "用户名可改（需唯一）；密码留空表示不修改")
    @PutMapping("/{id}")
    public Result<AdminUserVO> update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        return Result.ok("保存成功", adminUserService.update(id, request));
    }

    @Operation(summary = "删除用户", description = "逻辑删除，同时清空其角色绑定")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        adminUserService.delete(id);
        return Result.ok("删除成功", null);
    }

    @Operation(summary = "禁用 / 启用用户")
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest request) {
        adminUserService.updateStatus(id, request);
        return Result.ok("状态已更新", null);
    }

    @Operation(summary = "分配角色", description = "全量替换该用户的角色")
    @PutMapping("/{id}/roles")
    public Result<Void> assignRoles(@PathVariable Long id, @Valid @RequestBody AssignRolesRequest request) {
        adminUserService.assignRoles(id, request);
        return Result.ok("角色已更新", null);
    }
}
