package com.kb.platform.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.dto.RoleSaveRequest;
import com.kb.platform.dto.RoleVO;
import com.kb.platform.entity.KbRole;
import com.kb.platform.entity.KbUserRole;
import com.kb.platform.mapper.KbRoleMapper;
import com.kb.platform.mapper.KbUserRoleMapper;
import com.kb.platform.service.AdminRoleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 管理端角色管理实现。
 * <p>ADMIN / USER 是系统内置角色：可以改名，但不能改编码、不能删除（否则鉴权规则会失效）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminRoleServiceImpl implements AdminRoleService {

    private static final Set<String> BUILT_IN_CODES = Set.of("ADMIN", "USER");

    private final KbRoleMapper roleMapper;
    private final KbUserRoleMapper userRoleMapper;

    @Override
    public List<RoleVO> list() {
        return roleMapper.selectList(Wrappers.<KbRole>lambdaQuery().orderByAsc(KbRole::getId))
                .stream()
                .map(this::toVO)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleVO create(RoleSaveRequest request) {
        String roleCode = normalizeCode(request.getRoleCode());
        checkCodeUnique(roleCode, null);
        KbRole role = new KbRole();
        role.setRoleCode(roleCode);
        role.setRoleName(request.getRoleName().trim());
        roleMapper.insert(role);
        log.info("新增角色: id={}, code={}", role.getId(), roleCode);
        return toVO(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleVO update(Long id, RoleSaveRequest request) {
        KbRole role = requireRole(id);
        String roleCode = normalizeCode(request.getRoleCode());
        if (BUILT_IN_CODES.contains(role.getRoleCode()) && !role.getRoleCode().equals(roleCode)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "内置角色不允许修改编码");
        }
        if (!role.getRoleCode().equals(roleCode)) {
            checkCodeUnique(roleCode, id);
        }
        role.setRoleCode(roleCode);
        role.setRoleName(request.getRoleName().trim());
        roleMapper.updateById(role);
        return toVO(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        KbRole role = requireRole(id);
        if (BUILT_IN_CODES.contains(role.getRoleCode())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "内置角色不允许删除");
        }
        Long inUse = userRoleMapper.selectCount(Wrappers.<KbUserRole>lambdaQuery().eq(KbUserRole::getRoleId, id));
        if (inUse != null && inUse > 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该角色下还有用户，不能删除");
        }
        roleMapper.deleteById(id);
        log.info("删除角色: id={}, code={}", id, role.getRoleCode());
    }

    private KbRole requireRole(Long id) {
        KbRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "角色不存在");
        }
        return role;
    }

    private void checkCodeUnique(String roleCode, Long excludeId) {
        Long count = roleMapper.selectCount(Wrappers.<KbRole>lambdaQuery()
                .eq(KbRole::getRoleCode, roleCode)
                .ne(excludeId != null, KbRole::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "角色编码已存在");
        }
    }

    private String normalizeCode(String roleCode) {
        return roleCode.trim().toUpperCase(Locale.ROOT);
    }

    private RoleVO toVO(KbRole role) {
        return new RoleVO(role.getId(), role.getRoleCode(), role.getRoleName(), role.getCreateTime());
    }
}
