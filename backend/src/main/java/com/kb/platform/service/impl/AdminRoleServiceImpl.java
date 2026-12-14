package com.kb.platform.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kb.platform.dto.RoleVO;
import com.kb.platform.entity.KbRole;
import com.kb.platform.mapper.KbRoleMapper;
import com.kb.platform.service.AdminRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 角色查询实现：ADMIN / USER 由 Flyway 初始化，系统内固定，不再支持增删改。
 */
@Service
@RequiredArgsConstructor
public class AdminRoleServiceImpl implements AdminRoleService {

    private final KbRoleMapper roleMapper;

    @Override
    public List<RoleVO> list() {
        return roleMapper.selectList(Wrappers.<KbRole>lambdaQuery().orderByAsc(KbRole::getId))
                .stream()
                .map(this::toVO)
                .toList();
    }

    private RoleVO toVO(KbRole role) {
        return new RoleVO(role.getId(), role.getRoleCode(), role.getRoleName(), role.getCreateTime());
    }
}
