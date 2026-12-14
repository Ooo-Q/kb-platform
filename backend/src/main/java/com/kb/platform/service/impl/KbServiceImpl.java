package com.kb.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.dto.KbDocCount;
import com.kb.platform.dto.KbSaveRequest;
import com.kb.platform.dto.KbVO;
import com.kb.platform.dto.PageResult;
import com.kb.platform.entity.KbCategory;
import com.kb.platform.entity.KbChunk;
import com.kb.platform.entity.KbDocTag;
import com.kb.platform.entity.KbDocument;
import com.kb.platform.entity.KbKnowledgeBase;
import com.kb.platform.entity.KbUser;
import com.kb.platform.mapper.KbCategoryMapper;
import com.kb.platform.mapper.KbChunkMapper;
import com.kb.platform.mapper.KbDocTagMapper;
import com.kb.platform.mapper.KbDocumentMapper;
import com.kb.platform.mapper.KbKnowledgeBaseMapper;
import com.kb.platform.mapper.KbUserMapper;
import com.kb.platform.service.KbAccessHelper;
import com.kb.platform.service.KbService;
import com.kb.platform.service.MilvusVectorService;
import com.kb.platform.service.MinioStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库实现：可见性按 SPEC（is_public=1 所有人可见；私有库仅 owner 和 ADMIN）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KbServiceImpl implements KbService {

    private final KbKnowledgeBaseMapper kbMapper;
    private final KbCategoryMapper categoryMapper;
    private final KbDocumentMapper docMapper;
    private final KbDocTagMapper docTagMapper;
    private final KbUserMapper userMapper;
    private final KbChunkMapper chunkMapper;
    private final KbAccessHelper access;
    private final MinioStorageService storage;
    private final MilvusVectorService milvusVectorService;

    @Override
    public PageResult<KbVO> list(long pageNum, long pageSize, String keyword, Boolean mine) {
        Page<KbKnowledgeBase> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<KbKnowledgeBase> wrapper = Wrappers.lambdaQuery();
        if (Boolean.TRUE.equals(mine)) {
            wrapper.eq(KbKnowledgeBase::getOwnerId, access.currentUserId());
        } else if (!access.isAdmin()) {
            Long userId = access.currentUserId();
            wrapper.and(w -> w.eq(KbKnowledgeBase::getIsPublic, 1).or().eq(KbKnowledgeBase::getOwnerId, userId));
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(KbKnowledgeBase::getName, keyword.trim());
        }
        wrapper.orderByDesc(KbKnowledgeBase::getCreateTime);
        Page<KbKnowledgeBase> result = kbMapper.selectPage(page, wrapper);
        return new PageResult<>(result.getTotal(), toVOList(result.getRecords()));
    }

    @Override
    public KbVO detail(Long id) {
        KbKnowledgeBase kb = access.requireKb(id);
        access.checkVisible(kb);
        return toVOList(List.of(kb)).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public KbVO create(KbSaveRequest request) {
        KbKnowledgeBase kb = new KbKnowledgeBase();
        kb.setName(request.getName().trim());
        kb.setDescription(request.getDescription());
        kb.setOwnerId(access.currentUserId());
        kb.setIsPublic(request.getIsPublic() == null ? 1 : request.getIsPublic());
        kbMapper.insert(kb);
        log.info("创建知识库: id={}, name={}", kb.getId(), kb.getName());
        return toVOList(List.of(kb)).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public KbVO update(Long id, KbSaveRequest request) {
        KbKnowledgeBase kb = access.requireKb(id);
        access.checkManageable(kb);
        kb.setName(request.getName().trim());
        kb.setDescription(request.getDescription());
        if (request.getIsPublic() != null) {
            kb.setIsPublic(request.getIsPublic());
        }
        kbMapper.updateById(kb);
        return toVOList(List.of(kb)).get(0);
    }

    /** 删除知识库：级联删分类、文档（含对象存储文件、标签关联；切片/向量在阶段 4 补） */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        KbKnowledgeBase kb = access.requireKb(id);
        access.checkManageable(kb);

        List<KbDocument> docs = docMapper.selectList(Wrappers.<KbDocument>lambdaQuery().eq(KbDocument::getKbId, id));
        for (KbDocument doc : docs) {
            storage.remove(doc.getFilePath());
            docTagMapper.delete(Wrappers.<KbDocTag>lambdaQuery().eq(KbDocTag::getDocId, doc.getId()));
            chunkMapper.delete(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocId, doc.getId()));
            milvusVectorService.deleteByDocId(doc.getId());
        }
        if (!docs.isEmpty()) {
            docMapper.delete(Wrappers.<KbDocument>lambdaQuery().eq(KbDocument::getKbId, id));
        }
        categoryMapper.delete(Wrappers.<KbCategory>lambdaQuery().eq(KbCategory::getKbId, id));
        kbMapper.deleteById(id);
        log.info("删除知识库: id={}, 连带文档 {} 篇", id, docs.size());
    }

    private List<KbVO> toVOList(List<KbKnowledgeBase> kbs) {
        if (kbs.isEmpty()) {
            return List.of();
        }
        List<Long> kbIds = kbs.stream().map(KbKnowledgeBase::getId).toList();
        Map<Long, Long> docCountMap = new HashMap<>();
        for (KbDocCount row : docMapper.countByKbIds(kbIds)) {
            docCountMap.put(row.getKbId(), row.getCnt());
        }
        List<Long> ownerIds = kbs.stream().map(KbKnowledgeBase::getOwnerId).distinct().toList();
        Map<Long, String> ownerNameMap = new HashMap<>();
        for (KbUser user : userMapper.selectBatchIds(ownerIds)) {
            ownerNameMap.put(user.getId(), user.getNickname());
        }
        List<KbVO> list = new ArrayList<>(kbs.size());
        for (KbKnowledgeBase kb : kbs) {
            KbVO vo = new KbVO();
            vo.setId(kb.getId());
            vo.setName(kb.getName());
            vo.setDescription(kb.getDescription());
            vo.setOwnerId(kb.getOwnerId());
            vo.setOwnerName(ownerNameMap.get(kb.getOwnerId()));
            vo.setIsPublic(kb.getIsPublic());
            vo.setDocCount(docCountMap.getOrDefault(kb.getId(), 0L));
            vo.setCreateTime(kb.getCreateTime());
            list.add(vo);
        }
        return list;
    }
}
