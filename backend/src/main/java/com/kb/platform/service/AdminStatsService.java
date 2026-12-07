package com.kb.platform.service;

import com.kb.platform.dto.AdminStatsVO;
import com.kb.platform.mapper.KbDocumentMapper;
import com.kb.platform.mapper.KbKnowledgeBaseMapper;
import com.kb.platform.mapper.KbQaRecordMapper;
import com.kb.platform.mapper.KbUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 管理后台统计（ADMIN）。
 */
@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private final KbUserMapper userMapper;
    private final KbKnowledgeBaseMapper kbMapper;
    private final KbDocumentMapper docMapper;
    private final KbQaRecordMapper qaRecordMapper;

    public AdminStatsVO stats() {
        return new AdminStatsVO(
                userMapper.selectCount(null),
                kbMapper.selectCount(null),
                docMapper.selectCount(null),
                qaRecordMapper.selectCount(null));
    }
}
