package com.kb.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.dto.DocUpdateRequest;
import com.kb.platform.dto.DocVO;
import com.kb.platform.dto.PageResult;
import com.kb.platform.entity.KbCategory;
import com.kb.platform.entity.KbChunk;
import com.kb.platform.entity.KbDocTag;
import com.kb.platform.entity.KbDocument;
import com.kb.platform.entity.KbKnowledgeBase;
import com.kb.platform.entity.KbTag;
import com.kb.platform.mapper.KbCategoryMapper;
import com.kb.platform.mapper.KbChunkMapper;
import com.kb.platform.mapper.KbDocTagMapper;
import com.kb.platform.mapper.KbDocumentMapper;
import com.kb.platform.mapper.KbKnowledgeBaseMapper;
import com.kb.platform.mapper.KbTagMapper;
import com.kb.platform.mq.DocProcessPublisher;
import com.kb.platform.service.DocService;
import com.kb.platform.service.KbAccessHelper;
import com.kb.platform.service.MilvusVectorService;
import com.kb.platform.service.MinioStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 文档实现：原文件存对象存储，元数据存 MySQL；解析/切片/向量化在阶段 4 补。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocServiceImpl implements DocService {

    /** SPEC：只支持 PDF / Word / Markdown */
    private static final Set<String> ALLOWED_TYPES = Set.of("pdf", "doc", "docx", "md", "markdown");
    private static final long MAX_SIZE = 50L * 1024 * 1024;

    private final KbDocumentMapper docMapper;
    private final KbDocTagMapper docTagMapper;
    private final KbTagMapper tagMapper;
    private final KbKnowledgeBaseMapper kbMapper;
    private final KbCategoryMapper categoryMapper;
    private final KbChunkMapper chunkMapper;
    private final KbAccessHelper access;
    private final MinioStorageService storage;
    private final MilvusVectorService milvusVectorService;
    private final DocProcessPublisher docProcessPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocVO upload(MultipartFile file, Long kbId, Long categoryId, String tags, String requestTitle) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文件超过 50MB 限制");
        }
        KbKnowledgeBase kb = access.requireKb(kbId);
        access.checkManageable(kb);

        String originalName = StringUtils.hasText(file.getOriginalFilename())
                ? file.getOriginalFilename()
                : "unnamed";
        String ext = StringUtils.getFilenameExtension(originalName);
        ext = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(ext)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "只支持 PDF / Word / Markdown 文件");
        }

        String fallbackTitle = originalName.contains(".")
                ? originalName.substring(0, originalName.lastIndexOf('.'))
                : originalName;
        if (!StringUtils.hasText(fallbackTitle)) {
            fallbackTitle = originalName;
        }
        String title = StringUtils.hasText(requestTitle) ? requestTitle.trim() : fallbackTitle;
        if (title.length() > 200) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标题最长 200 个字符");
        }

        String objectName = String.format("kb/%d/%s/%s.%s", kbId,
                LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE),
                UUID.randomUUID().toString().replace("-", ""), ext);
        try (InputStream inputStream = file.getInputStream()) {
            storage.upload(objectName, inputStream, file.getSize(), file.getContentType());
        } catch (IOException e) {
            throw new BusinessException(ResultCode.SERVER_ERROR, "读取上传文件失败");
        }

        KbDocument doc = new KbDocument();
        doc.setKbId(kbId);
        doc.setCategoryId(categoryId);
        doc.setTitle(title.trim());
        doc.setFileName(originalName);
        doc.setFilePath(objectName);
        doc.setFileSize(file.getSize());
        doc.setFileType(ext);
        doc.setStatus(0);
        doc.setChunkCount(0);
        doc.setCreateBy(access.currentUserId());
        docMapper.insert(doc);

        bindTags(doc.getId(), resolveTagIds(tags));
        log.info("文档上传成功: id={}, kbId={}, file={}", doc.getId(), kbId, originalName);
        // 事务提交后再发消息，避免消费者读不到刚插入的文档行
        publishAfterCommit(doc.getId());
        return toVOList(List.of(doc)).get(0);
    }

    @Override
    public PageResult<DocVO> page(long pageNum, long pageSize, Long kbId, Long categoryId, Integer status, String keyword, Boolean mine) {
        LambdaQueryWrapper<KbDocument> wrapper;
        if (kbId != null) {
            KbKnowledgeBase kb = access.requireKb(kbId);
            access.checkVisible(kb);
            wrapper = Wrappers.lambdaQuery();
            wrapper.eq(KbDocument::getKbId, kbId);
        } else {
            wrapper = visibleDocWrapper();
        }
        if (categoryId != null) {
            wrapper.eq(KbDocument::getCategoryId, categoryId);
        }
        if (status != null) {
            wrapper.eq(KbDocument::getStatus, status);
        }
        if (Boolean.TRUE.equals(mine)) {
            wrapper.eq(KbDocument::getCreateBy, access.currentUserId());
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(KbDocument::getTitle, kw).or().like(KbDocument::getContent, kw));
        }
        wrapper.orderByDesc(KbDocument::getCreateTime);

        Page<KbDocument> page = new Page<>(pageNum, pageSize);
        Page<KbDocument> result = docMapper.selectPage(page, wrapper);
        return new PageResult<>(result.getTotal(), toVOList(result.getRecords()));
    }

    @Override
    public DocVO detail(Long id) {
        KbDocument doc = requireDoc(id);
        KbKnowledgeBase kb = access.requireKb(doc.getKbId());
        access.checkVisible(kb);
        DocVO vo = toVOList(List.of(doc)).get(0);
        vo.setContent(doc.getContent());
        vo.setDownloadUrl(storage.presignedGetUrl(doc.getFilePath()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocVO update(Long id, DocUpdateRequest request) {
        KbDocument doc = requireDoc(id);
        KbKnowledgeBase kb = access.requireKb(doc.getKbId());
        checkWritable(doc, kb);

        if (request.getCategoryId() != null) {
            KbCategory category = categoryMapper.selectById(request.getCategoryId());
            if (category == null || !category.getKbId().equals(doc.getKbId())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "分类不存在或不属于该知识库");
            }
        }
        docMapper.update(null, Wrappers.<KbDocument>lambdaUpdate()
                .eq(KbDocument::getId, id)
                .set(KbDocument::getTitle, request.getTitle().trim())
                .set(KbDocument::getCategoryId, request.getCategoryId()));

        if (request.getTagIds() != null) {
            bindTags(id, request.getTagIds());
        }
        KbDocument fresh = docMapper.selectById(id);
        return toVOList(List.of(fresh)).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        KbDocument doc = requireDoc(id);
        KbKnowledgeBase kb = access.requireKb(doc.getKbId());
        checkWritable(doc, kb);

        storage.remove(doc.getFilePath());
        docTagMapper.delete(Wrappers.<KbDocTag>lambdaQuery().eq(KbDocTag::getDocId, id));
        chunkMapper.delete(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocId, id));
        milvusVectorService.deleteByDocId(id);
        docMapper.deleteById(id);
        log.info("删除文档: id={}, file={}", id, doc.getFilePath());
    }

    @Override
    public List<DocVO> search(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请输入搜索关键词");
        }
        String kw = keyword.trim();
        LambdaQueryWrapper<KbDocument> wrapper = visibleDocWrapper();
        wrapper.and(w -> w.like(KbDocument::getTitle, kw).or().like(KbDocument::getContent, kw));
        wrapper.orderByDesc(KbDocument::getCreateTime);
        wrapper.last("LIMIT 50");
        return toVOList(docMapper.selectList(wrapper));
    }

    /** 事务提交后发 MQ 消息（异步解析 + 向量化） */
    private void publishAfterCommit(Long docId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    docProcessPublisher.publish(docId);
                }
            });
        } else {
            docProcessPublisher.publish(docId);
        }
    }

    private KbDocument requireDoc(Long id) {
        KbDocument doc = docMapper.selectById(id);
        if (doc == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        }
        return doc;
    }

    /** 文档的写权限：上传者本人 / 知识库 owner / ADMIN */
    private void checkWritable(KbDocument doc, KbKnowledgeBase kb) {
        if (access.isAdmin() || doc.getCreateBy().equals(access.currentUserId())
                || kb.getOwnerId().equals(access.currentUserId())) {
            return;
        }
        throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该文档");
    }

    /** 只查当前用户可见知识库下的文档 */
    private LambdaQueryWrapper<KbDocument> visibleDocWrapper() {
        LambdaQueryWrapper<KbDocument> wrapper = Wrappers.lambdaQuery();
        if (access.isAdmin()) {
            return wrapper;
        }
        Long userId = access.currentUserId();
        List<Long> visibleKbIds = kbMapper.selectList(Wrappers.<KbKnowledgeBase>lambdaQuery()
                        .and(w -> w.eq(KbKnowledgeBase::getIsPublic, 1).or().eq(KbKnowledgeBase::getOwnerId, userId)))
                .stream()
                .map(KbKnowledgeBase::getId)
                .toList();
        if (visibleKbIds.isEmpty()) {
            wrapper.eq(KbDocument::getId, -1L);
        } else {
            wrapper.in(KbDocument::getKbId, visibleKbIds);
        }
        return wrapper;
    }

    /** 逗号分隔的标签名 → 标签 id（不存在则新建） */
    private List<Long> resolveTagIds(String tagsRaw) {
        if (!StringUtils.hasText(tagsRaw)) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (String raw : tagsRaw.split(",")) {
            String name = raw.trim();
            if (name.isEmpty()) {
                continue;
            }
            if (name.length() > 50) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "标签名最长 50 个字符");
            }
            KbTag tag = tagMapper.selectOne(Wrappers.<KbTag>lambdaQuery().eq(KbTag::getName, name));
            if (tag == null) {
                tag = new KbTag();
                tag.setName(name);
                tagMapper.insert(tag);
            }
            ids.add(tag.getId());
        }
        return ids.stream().distinct().toList();
    }

    private void bindTags(Long docId, List<Long> tagIds) {
        List<Long> distinct = tagIds.stream().filter(Objects::nonNull).distinct().toList();
        if (!distinct.isEmpty()) {
            List<KbTag> existing = tagMapper.selectBatchIds(distinct);
            if (existing.size() != distinct.size()) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "存在无效的标签");
            }
        }
        docTagMapper.delete(Wrappers.<KbDocTag>lambdaQuery().eq(KbDocTag::getDocId, docId));
        for (Long tagId : distinct) {
            KbDocTag relation = new KbDocTag();
            relation.setDocId(docId);
            relation.setTagId(tagId);
            docTagMapper.insert(relation);
        }
    }

    private List<DocVO> toVOList(List<KbDocument> docs) {
        if (docs.isEmpty()) {
            return List.of();
        }
        List<Long> docIds = docs.stream().map(KbDocument::getId).toList();
        Map<Long, List<String>> tagMap = new HashMap<>();
        List<KbDocTag> relations = docTagMapper.selectList(Wrappers.<KbDocTag>lambdaQuery()
                .in(KbDocTag::getDocId, docIds));
        if (!relations.isEmpty()) {
            List<Long> tagIds = relations.stream().map(KbDocTag::getTagId).distinct().toList();
            Map<Long, String> nameById = new HashMap<>();
            for (KbTag tag : tagMapper.selectBatchIds(tagIds)) {
                nameById.put(tag.getId(), tag.getName());
            }
            for (KbDocTag relation : relations) {
                String name = nameById.get(relation.getTagId());
                if (name != null) {
                    tagMap.computeIfAbsent(relation.getDocId(), key -> new ArrayList<>()).add(name);
                }
            }
        }
        List<Long> kbIds = docs.stream().map(KbDocument::getKbId).distinct().toList();
        Map<Long, String> kbNameMap = new HashMap<>();
        for (KbKnowledgeBase kb : kbMapper.selectBatchIds(kbIds)) {
            kbNameMap.put(kb.getId(), kb.getName());
        }
        List<DocVO> list = new ArrayList<>(docs.size());
        for (KbDocument doc : docs) {
            DocVO vo = new DocVO();
            vo.setId(doc.getId());
            vo.setKbId(doc.getKbId());
            vo.setKbName(kbNameMap.get(doc.getKbId()));
            vo.setCategoryId(doc.getCategoryId());
            vo.setTitle(doc.getTitle());
            vo.setFileName(doc.getFileName());
            vo.setFileSize(doc.getFileSize());
            vo.setFileType(doc.getFileType());
            vo.setStatus(doc.getStatus());
            vo.setChunkCount(doc.getChunkCount());
            vo.setCreateBy(doc.getCreateBy());
            vo.setCreateTime(doc.getCreateTime());
            vo.setTags(tagMap.getOrDefault(doc.getId(), new ArrayList<>()));
            list.add(vo);
        }
        return list;
    }
}
