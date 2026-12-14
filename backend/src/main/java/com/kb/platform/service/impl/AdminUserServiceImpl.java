package com.kb.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.dto.AdminUserVO;
import com.kb.platform.dto.AssignRolesRequest;
import com.kb.platform.dto.PageResult;
import com.kb.platform.dto.UserCreateRequest;
import com.kb.platform.dto.UserRoleCode;
import com.kb.platform.dto.UserStatusRequest;
import com.kb.platform.dto.UserUpdateRequest;
import com.kb.platform.entity.KbRole;
import com.kb.platform.entity.KbUser;
import com.kb.platform.entity.KbUserRole;
import com.kb.platform.mapper.KbRoleMapper;
import com.kb.platform.mapper.KbUserMapper;
import com.kb.platform.mapper.KbUserRoleMapper;
import com.kb.platform.security.SecurityUtils;
import com.kb.platform.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 管理端用户管理实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private static final String ROLE_USER = "USER";
    private static final int STATUS_ENABLED = 1;
    private static final int STATUS_DISABLED = 0;

    private final KbUserMapper userMapper;
    private final KbRoleMapper roleMapper;
    private final KbUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public PageResult<AdminUserVO> list(long pageNum, long pageSize, String keyword) {
        Page<KbUser> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<KbUser> wrapper = Wrappers.lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(KbUser::getUsername, kw).or().like(KbUser::getNickname, kw));
        }
        wrapper.orderByDesc(KbUser::getCreateTime);
        Page<KbUser> result = userMapper.selectPage(page, wrapper);
        return new PageResult<>(result.getTotal(), toVOList(result.getRecords()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminUserVO create(UserCreateRequest request) {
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
        user.setStatus(request.getStatus() == null ? STATUS_ENABLED : request.getStatus());
        userMapper.insert(user);

        List<Long> roleIds = request.getRoleIds();
        if (roleIds == null || roleIds.isEmpty()) {
            KbRole userRole = roleMapper.selectOne(Wrappers.<KbRole>lambdaQuery().eq(KbRole::getRoleCode, ROLE_USER));
            if (userRole == null) {
                throw new BusinessException(ResultCode.SERVER_ERROR, "系统缺少 USER 角色");
            }
            roleIds = List.of(userRole.getId());
        }
        bindRoles(user.getId(), roleIds);
        log.info("管理端新增用户: id={}, username={}, roles={}", user.getId(), username, roleCodes(user.getId()));
        return toVO(user, roleCodes(user.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminUserVO update(Long id, UserUpdateRequest request) {
        KbUser user = requireUser(id);
        if (request.getStatus() != null && request.getStatus() == STATUS_DISABLED) {
            checkNotSelf(id, "不能禁用当前登录用户");
        }
        String username = request.getUsername().trim();
        if (!username.equals(user.getUsername())) {
            Long exists = userMapper.selectCount(Wrappers.<KbUser>lambdaQuery()
                    .eq(KbUser::getUsername, username)
                    .ne(KbUser::getId, id));
            if (exists != null && exists > 0) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "用户名已被占用");
            }
            user.setUsername(username);
        }
        user.setNickname(request.getNickname().trim());
        user.setEmail(request.getEmail());
        if (request.getStatus() != null) {
            user.setStatus(request.getStatus());
        }
        if (StringUtils.hasText(request.getPassword())) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        userMapper.updateById(user);

        if (request.getRoleIds() != null && !request.getRoleIds().isEmpty()) {
            checkNotSelf(id, "不能修改当前登录用户的角色");
            bindRoles(id, request.getRoleIds());
        }
        return toVO(user, roleCodes(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        checkNotSelf(id, "不能删除当前登录用户");
        KbUser user = requireUser(id);
        // 逻辑删除后唯一索引仍占着用户名，这里改名让位，保证同名可以重新注册
        String released = user.getUsername() + "_deleted_" + id;
        if (released.length() > 50) {
            released = released.substring(0, 50);
        }
        user.setUsername(released);
        userMapper.updateById(user);
        userMapper.deleteById(id);
        userRoleMapper.delete(Wrappers.<KbUserRole>lambdaQuery().eq(KbUserRole::getUserId, id));
        log.info("管理端删除用户: id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, UserStatusRequest request) {
        if (request.getStatus() != null && request.getStatus() == STATUS_DISABLED) {
            checkNotSelf(id, "不能禁用当前登录用户");
        }
        KbUser user = requireUser(id);
        user.setStatus(request.getStatus());
        userMapper.updateById(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long id, AssignRolesRequest request) {
        checkNotSelf(id, "不能修改当前登录用户的角色");
        requireUser(id);
        bindRoles(id, request.getRoleIds());
    }

    private KbUser requireUser(Long id) {
        KbUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private void checkNotSelf(Long id, String message) {
        if (id.equals(SecurityUtils.getUserId())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, message);
        }
    }

    /** 全量替换用户角色（先校验角色是否存在，再删旧插新） */
    private void bindRoles(Long userId, List<Long> roleIds) {
        List<Long> distinct = roleIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "至少选择一个角色");
        }
        List<KbRole> roles = roleMapper.selectBatchIds(distinct);
        if (roles.size() != distinct.size()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "存在无效的角色");
        }
        userRoleMapper.delete(Wrappers.<KbUserRole>lambdaQuery().eq(KbUserRole::getUserId, userId));
        for (Long roleId : distinct) {
            KbUserRole relation = new KbUserRole();
            relation.setUserId(userId);
            relation.setRoleId(roleId);
            userRoleMapper.insert(relation);
        }
    }

    private List<String> roleCodes(Long userId) {
        return roleMapper.selectByUserId(userId).stream()
                .map(KbRole::getRoleCode)
                .toList();
    }

    private List<AdminUserVO> toVOList(List<KbUser> users) {
        if (users.isEmpty()) {
            return List.of();
        }
        List<Long> userIds = users.stream().map(KbUser::getId).toList();
        Map<Long, List<String>> roleMap = new HashMap<>();
        for (UserRoleCode row : roleMapper.selectRoleCodesByUserIds(userIds)) {
            roleMap.computeIfAbsent(row.getUserId(), key -> new ArrayList<>()).add(row.getRoleCode());
        }
        return users.stream()
                .map(user -> toVO(user, roleMap.getOrDefault(user.getId(), new ArrayList<>())))
                .toList();
    }

    private AdminUserVO toVO(KbUser user, List<String> roles) {
        return new AdminUserVO(user.getId(), user.getUsername(), user.getNickname(),
                user.getEmail(), user.getStatus(), roles, user.getCreateTime());
    }
}
