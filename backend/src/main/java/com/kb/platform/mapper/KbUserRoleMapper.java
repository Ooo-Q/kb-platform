package com.kb.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kb.platform.entity.KbUserRole;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户-角色关联 Mapper。
 */
@Mapper
public interface KbUserRoleMapper extends BaseMapper<KbUserRole> {
}
