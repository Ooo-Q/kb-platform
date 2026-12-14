package com.kb.platform.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.dto.LoginRequest;
import com.kb.platform.dto.LoginResponse;
import com.kb.platform.dto.PasswordChangeRequest;
import com.kb.platform.dto.ProfileUpdateRequest;
import com.kb.platform.dto.RegisterRequest;
import com.kb.platform.dto.UserVO;
import com.kb.platform.entity.KbRole;
import com.kb.platform.entity.KbUser;
import com.kb.platform.entity.KbUserRole;
import com.kb.platform.mapper.KbRoleMapper;
import com.kb.platform.mapper.KbUserMapper;
import com.kb.platform.mapper.KbUserRoleMapper;
import com.kb.platform.security.JwtTokenProvider;
import com.kb.platform.security.LoginUser;
import com.kb.platform.security.SecurityUtils;
import com.kb.platform.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 认证授权实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String ROLE_USER = "USER";

    private final KbUserMapper userMapper;
    private final KbRoleMapper roleMapper;
    private final KbUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO register(RegisterRequest request) {
        String username = request.getUsername().trim();
        Long exists = userMapper.selectCount(Wrappers.<KbUser>lambdaQuery().eq(KbUser::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "用户名已存在");
        }

        KbUser user = new KbUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(request.getNickname().trim());
        user.setEmail(request.getEmail());
        user.setStatus(1);
        userMapper.insert(user);

        KbRole userRole = roleMapper.selectOne(Wrappers.<KbRole>lambdaQuery().eq(KbRole::getRoleCode, ROLE_USER));
        if (userRole == null) {
            throw new BusinessException(ResultCode.SERVER_ERROR, "系统缺少 USER 角色，请检查 V1 初始化脚本");
        }
        KbUserRole relation = new KbUserRole();
        relation.setUserId(user.getId());
        relation.setRoleId(userRole.getId());
        userRoleMapper.insert(relation);

        log.info("新用户注册成功: id={}, username={}", user.getId(), username);
        return toUserVO(user, List.of(ROLE_USER));
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        KbUser user = userMapper.selectOne(Wrappers.<KbUser>lambdaQuery()
                .eq(KbUser::getUsername, request.getUsername().trim()));
        // 用户不存在与密码错误返回同一句提示，避免被枚举用户名
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已被禁用，请联系管理员");
        }
        List<String> roles = loadRoleCodes(user.getId());
        String token = jwtTokenProvider.createToken(user.getId(), user.getUsername(), roles);
        log.info("用户登录成功: id={}, username={}, roles={}", user.getId(), user.getUsername(), roles);
        return new LoginResponse(token, toUserVO(user, roles));
    }

    @Override
    public UserVO currentUser() {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        KbUser user = userMapper.selectById(loginUser.getId());
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户不存在或已被删除");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已被禁用");
        }
        return toUserVO(user, loadRoleCodes(user.getId()));
    }

    @Override
    public void logout() {
        // 单 token + 无黑名单：不做任何服务端操作，前端删除 localStorage 中的 token 即可
        log.debug("用户登出（客户端清除 token）: {}", SecurityUtils.getLoginUser().getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateProfile(ProfileUpdateRequest request) {
        KbUser user = currentUserEntity();
        String username = request.getUsername().trim();
        if (!username.equals(user.getUsername())) {
            Long exists = userMapper.selectCount(Wrappers.<KbUser>lambdaQuery()
                    .eq(KbUser::getUsername, username)
                    .ne(KbUser::getId, user.getId()));
            if (exists != null && exists > 0) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "用户名已被占用");
            }
            user.setUsername(username);
        }
        user.setNickname(request.getNickname().trim());
        user.setEmail(request.getEmail());
        userMapper.updateById(user);
        log.info("修改个人资料: id={}", user.getId());
        return toUserVO(user, loadRoleCodes(user.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(PasswordChangeRequest request) {
        KbUser user = currentUserEntity();
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "原密码不正确");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userMapper.updateById(user);
        log.info("修改密码: id={}", user.getId());
    }

    private KbUser currentUserEntity() {
        KbUser user = userMapper.selectById(SecurityUtils.getLoginUser().getId());
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户不存在或已被删除");
        }
        return user;
    }

    private List<String> loadRoleCodes(Long userId) {
        return roleMapper.selectByUserId(userId).stream()
                .map(KbRole::getRoleCode)
                .toList();
    }

    private UserVO toUserVO(KbUser user, List<String> roles) {
        UserVO vo = new UserVO(user.getId(), user.getUsername(), user.getNickname(), roles);
        vo.setEmail(user.getEmail());
        return vo;
    }
}
