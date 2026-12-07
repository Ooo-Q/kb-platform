package com.kb.platform.service;

import com.kb.platform.dto.AdminUserVO;
import com.kb.platform.dto.AssignRolesRequest;
import com.kb.platform.dto.PageResult;
import com.kb.platform.dto.UserCreateRequest;
import com.kb.platform.dto.UserStatusRequest;
import com.kb.platform.dto.UserUpdateRequest;

/**
 * 管理端用户管理。
 */
public interface AdminUserService {

    PageResult<AdminUserVO> list(long pageNum, long pageSize, String keyword);

    AdminUserVO create(UserCreateRequest request);

    AdminUserVO update(Long id, UserUpdateRequest request);

    void delete(Long id);

    void updateStatus(Long id, UserStatusRequest request);

    void assignRoles(Long id, AssignRolesRequest request);
}
