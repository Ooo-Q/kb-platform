package com.kb.platform.service;

import com.kb.platform.dto.KbSaveRequest;
import com.kb.platform.dto.KbVO;
import com.kb.platform.dto.PageResult;

/**
 * 知识库服务。
 */
public interface KbService {

    PageResult<KbVO> list(long pageNum, long pageSize, String keyword, Boolean mine);

    KbVO detail(Long id);

    KbVO create(KbSaveRequest request);

    KbVO update(Long id, KbSaveRequest request);

    void delete(Long id);
}
