package com.kb.platform.service;

import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.entity.KbKnowledgeBase;
import com.kb.platform.mapper.KbKnowledgeBaseMapper;
import com.kb.platform.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 知识库可见性 / 操作权限判断（is_public=1 所有人可见；私有库仅 owner 和 ADMIN）。
 */
@Component
@RequiredArgsConstructor
public class KbAccessHelper {

    private final KbKnowledgeBaseMapper kbMapper;

    public boolean isAdmin() {
        return SecurityUtils.getLoginUser().getRoles().contains("ADMIN");
    }

    public Long currentUserId() {
        return SecurityUtils.getUserId();
    }

    public KbKnowledgeBase requireKb(Long id) {
        KbKnowledgeBase kb = kbMapper.selectById(id);
        if (kb == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "知识库不存在");
        }
        return kb;
    }

    /** 能否看到（公开 / owner / ADMIN） */
    public void checkVisible(KbKnowledgeBase kb) {
        if (isAdmin() || kb.getOwnerId().equals(currentUserId()) || Integer.valueOf(1).equals(kb.getIsPublic())) {
            return;
        }
        throw new BusinessException(ResultCode.FORBIDDEN, "无权访问该知识库（私有）");
    }

    /** 能否管理（owner / ADMIN） */
    public void checkManageable(KbKnowledgeBase kb) {
        if (isAdmin() || kb.getOwnerId().equals(currentUserId())) {
            return;
        }
        throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该知识库");
    }
}
