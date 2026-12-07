package com.kb.platform.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.dto.TagSaveRequest;
import com.kb.platform.dto.TagVO;
import com.kb.platform.entity.KbDocTag;
import com.kb.platform.entity.KbTag;
import com.kb.platform.mapper.KbDocTagMapper;
import com.kb.platform.mapper.KbTagMapper;
import com.kb.platform.service.TagService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 标签实现。
 */
@Service
@RequiredArgsConstructor
public class TagServiceImpl implements TagService {

    private final KbTagMapper tagMapper;
    private final KbDocTagMapper docTagMapper;

    @Override
    public List<TagVO> list() {
        return tagMapper.selectList(Wrappers.<KbTag>lambdaQuery().orderByAsc(KbTag::getId))
                .stream()
                .map(tag -> new TagVO(tag.getId(), tag.getName()))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TagVO create(TagSaveRequest request) {
        String name = request.getName().trim();
        Long exists = tagMapper.selectCount(Wrappers.<KbTag>lambdaQuery().eq(KbTag::getName, name));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标签已存在");
        }
        KbTag tag = new KbTag();
        tag.setName(name);
        tagMapper.insert(tag);
        return new TagVO(tag.getId(), tag.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        KbTag tag = tagMapper.selectById(id);
        if (tag == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "标签不存在");
        }
        docTagMapper.delete(Wrappers.<KbDocTag>lambdaQuery().eq(KbDocTag::getTagId, id));
        // 物理删除：避免唯一索引被已删除的同名标签占用
        tagMapper.deletePhysically(id);
    }
}
