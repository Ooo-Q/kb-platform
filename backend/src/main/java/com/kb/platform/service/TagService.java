package com.kb.platform.service;

import com.kb.platform.dto.TagSaveRequest;
import com.kb.platform.dto.TagVO;

import java.util.List;

/**
 * 标签服务。
 */
public interface TagService {

    List<TagVO> list();

    TagVO create(TagSaveRequest request);

    void delete(Long id);
}
