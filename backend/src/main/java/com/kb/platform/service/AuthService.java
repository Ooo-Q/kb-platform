package com.kb.platform.service;

import com.kb.platform.dto.LoginRequest;
import com.kb.platform.dto.LoginResponse;
import com.kb.platform.dto.PasswordChangeRequest;
import com.kb.platform.dto.ProfileUpdateRequest;
import com.kb.platform.dto.RegisterRequest;
import com.kb.platform.dto.UserVO;

/**
 * 认证授权服务。
 */
public interface AuthService {

    /** 注册：用户名唯一，密码 BCrypt 加密，默认分配 USER 角色 */
    UserVO register(RegisterRequest request);

    /** 登录：校验密码，签发 24 小时 JWT */
    LoginResponse login(LoginRequest request);

    /** 当前登录用户信息（实时查库，保证角色/状态最新） */
    UserVO currentUser();

    /** 登出：单 token 无黑名单，服务端不保存状态 */
    void logout();

    /** 修改昵称 / 邮箱 */
    UserVO updateProfile(ProfileUpdateRequest request);

    /** 修改密码（校验原密码） */
    void changePassword(PasswordChangeRequest request);
}
