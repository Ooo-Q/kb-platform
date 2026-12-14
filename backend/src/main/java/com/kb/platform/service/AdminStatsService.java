package com.kb.platform.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kb.platform.dto.AdminStatsVO;
import com.kb.platform.dto.RecentDocVO;
import com.kb.platform.dto.RecentUserVO;
import com.kb.platform.entity.KbDocument;
import com.kb.platform.entity.KbKnowledgeBase;
import com.kb.platform.entity.KbUser;
import com.kb.platform.mapper.KbDocumentMapper;
import com.kb.platform.mapper.KbKnowledgeBaseMapper;
import com.kb.platform.mapper.KbQaRecordMapper;
import com.kb.platform.mapper.KbUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理后台统计（ADMIN）。
 */
@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private static final int RECENT_LIMIT = 5;

    private final KbUserMapper userMapper;
    private final KbKnowledgeBaseMapper kbMapper;
    private final KbDocumentMapper docMapper;
    private final KbQaRecordMapper qaRecordMapper;

    public AdminStatsVO stats() {
        AdminStatsVO vo = new AdminStatsVO();
        vo.setUserCount(userMapper.selectCount(null));
        vo.setKbCount(kbMapper.selectCount(null));
        vo.setDocCount(docMapper.selectCount(null));
        vo.setQaCount(qaRecordMapper.selectCount(null));
        vo.setProcessingDocs(docMapper.selectCount(Wrappers.<KbDocument>lambdaQuery()
                .eq(KbDocument::getStatus, 0)));
        vo.setFailedDocs(docMapper.selectCount(Wrappers.<KbDocument>lambdaQuery()
                .eq(KbDocument::getStatus, 2)));

        List<KbDocument> docs = docMapper.selectList(Wrappers.<KbDocument>lambdaQuery()
                .orderByDesc(KbDocument::getCreateTime)
                .last("LIMIT " + RECENT_LIMIT));
        Map<Long, String> kbNames = new HashMap<>();
        if (!docs.isEmpty()) {
            List<Long> kbIds = docs.stream().map(KbDocument::getKbId).distinct().toList();
            for (KbKnowledgeBase kb : kbMapper.selectBatchIds(kbIds)) {
                kbNames.put(kb.getId(), kb.getName());
            }
        }
        List<RecentDocVO> recentDocs = new ArrayList<>(docs.size());
        for (KbDocument doc : docs) {
            recentDocs.add(new RecentDocVO(doc.getId(), doc.getTitle(),
                    kbNames.getOrDefault(doc.getKbId(), "未知知识库"), doc.getStatus(), doc.getCreateTime()));
        }
        vo.setRecentDocs(recentDocs);

        List<KbUser> users = userMapper.selectList(Wrappers.<KbUser>lambdaQuery()
                .orderByDesc(KbUser::getCreateTime)
                .last("LIMIT " + RECENT_LIMIT));
        List<RecentUserVO> recentUsers = new ArrayList<>(users.size());
        for (KbUser user : users) {
            recentUsers.add(new RecentUserVO(user.getId(), user.getUsername(), user.getNickname(), user.getCreateTime()));
        }
        vo.setRecentUsers(recentUsers);
        return vo;
    }
}
