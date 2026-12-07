package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 管理端编辑用户（用户名不可改；密码留空表示不改）。
 */
@Data
@Schema(description = "编辑用户请求")
public class UserUpdateRequest {

    @Schema(description = "新密码，留空表示不修改")
    @Size(min = 6, max = 32, message = "密码长度需在 6-32 位之间")
    private String password;

    @Schema(description = "昵称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "昵称不能为空")
    @Size(max = 50, message = "昵称最长 50 个字")
    private String nickname;

    @Schema(description = "邮箱，可空")
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱最长 100 个字符")
    private String email;

    @Schema(description = "0=禁用 1=正常")
    private Integer status;

    @Schema(description = "角色 id 列表，不传表示不修改角色")
    private List<Long> roleIds;
}
