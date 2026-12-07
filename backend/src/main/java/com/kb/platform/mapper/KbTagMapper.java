package com.kb.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kb.platform.entity.KbTag;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 标签 Mapper。
 * <p>标签用物理删除：kb_tag.name 是唯一索引，逻辑删除会占着名字导致同名标签无法再创建。</p>
 */
@Mapper
public interface KbTagMapper extends BaseMapper<KbTag> {

    /** 物理删除标签（绕过 @TableLogic） */
    @Delete("DELETE FROM kb_tag WHERE id = #{id}")
    int deletePhysically(@Param("id") Long id);
}
