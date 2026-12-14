package com.kb.platform.service;

import com.kb.platform.dto.RoleVO;

import java.util.List;

/**
 * 角色查询（系统固定 ADMIN / USER）。
 */
public interface AdminRoleService {

    List<RoleVO> list();
}
