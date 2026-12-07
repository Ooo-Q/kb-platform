package com.kb.platform.service;

import com.kb.platform.dto.RoleSaveRequest;
import com.kb.platform.dto.RoleVO;

import java.util.List;

/**
 * 管理端角色管理。
 */
public interface AdminRoleService {

    List<RoleVO> list();

    RoleVO create(RoleSaveRequest request);

    RoleVO update(Long id, RoleSaveRequest request);

    void delete(Long id);
}
