package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.LoginRequest;
import com.kb.platform.dto.LoginResponse;
import com.kb.platform.dto.PasswordChangeRequest;
import com.kb.platform.dto.ProfileUpdateRequest;
import com.kb.platform.dto.RegisterRequest;
import com.kb.platform.dto.UserVO;
import com.kb.platform.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证授权接口：注册 / 登录 / 登出 / 当前用户。
 */
@Tag(name = "认证授权")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "注册", description = "用户名唯一，密码 BCrypt 加密，默认分配 USER 角色")
    @PostMapping("/register")
    public Result<UserVO> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok("注册成功", authService.register(request));
    }

    @Operation(summary = "登录", description = "返回 24 小时有效的 JWT 与用户信息")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok("登录成功", authService.login(request));
    }

    @Operation(summary = "登出", description = "单 token 无黑名单，服务端仅记录日志，前端清除 token 即可")
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok("登出成功", null);
    }

    @Operation(summary = "当前用户信息")
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.currentUser());
    }

    @Operation(summary = "修改个人资料", description = "昵称必填，邮箱可空")
    @PutMapping("/me")
    public Result<UserVO> updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        return Result.ok("保存成功", authService.updateProfile(request));
    }

    @Operation(summary = "修改密码", description = "需要校验原密码；单 token 无黑名单，改密后旧 token 仍有效至过期")
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        authService.changePassword(request);
        return Result.ok("密码已修改", null);
    }
}