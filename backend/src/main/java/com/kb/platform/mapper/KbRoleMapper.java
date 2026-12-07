package com.kb.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kb.platform.dto.UserRoleCode;
import com.kb.platform.entity.KbRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色表 Mapper。
 */
@Mapper
public interface KbRoleMapper extends BaseMapper<KbRole> {

    /**
     * 查某个用户拥有的角色（走 kb_user_role 关联）。
     */
    @Select("SELECT r.* FROM kb_role r "
            + "INNER JOIN kb_user_role ur ON ur.role_id = r.id "
            + "WHERE ur.user_id = #{userId} AND r.deleted = 0")
    List<KbRole> selectByUserId(@Param("userId") Long userId);

    /**
     * 批量查多个用户的角色编码（管理端列表用，避免 N+1 查询）。
     */
    @Select("<script>"
            + "SELECT ur.user_id AS userId, r.role_code AS roleCode "
            + "FROM kb_role r INNER JOIN kb_user_role ur ON ur.role_id = r.id "
            + "WHERE r.deleted = 0 AND ur.user_id IN "
            + "<foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<UserRoleCode> selectRoleCodesByUserIds(@Param("userIds") List<Long> userIds);
}
