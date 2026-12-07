package com.kb.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 批量查询用户角色时的中间行：userId + roleCode。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRoleCode {

    private Long userId;

    private String roleCode;
}
