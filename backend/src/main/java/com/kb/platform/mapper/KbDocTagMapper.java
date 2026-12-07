package com.kb.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kb.platform.entity.KbDocTag;
import org.apache.ibatis.annotations.Mapper;

/**
 * 文档-标签关联 Mapper。
 */
@Mapper
public interface KbDocTagMapper extends BaseMapper<KbDocTag> {
}
