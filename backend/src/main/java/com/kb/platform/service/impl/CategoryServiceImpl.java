package com.kb.platform.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.dto.CategoryNode;
import com.kb.platform.dto.CategorySaveRequest;
import com.kb.platform.entity.KbCategory;
import com.kb.platform.entity.KbDocument;
import com.kb.platform.entity.KbKnowledgeBase;
import com.kb.platform.mapper.KbCategoryMapper;
import com.kb.platform.mapper.KbDocumentMapper;
import com.kb.platform.service.CategoryService;
import com.kb.platform.service.KbAccessHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 分类实现：树形结构，删除分类时级联删子分类并把文档的分类置空。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final KbCategoryMapper categoryMapper;
    private final KbDocumentMapper docMapper;
    private final KbAccessHelper access;

    @Override
    public List<CategoryNode> tree(Long kbId) {
        KbKnowledgeBase kb = access.requireKb(kbId);
        access.checkVisible(kb);

        List<KbCategory> categories = categoryMapper.selectList(Wrappers.<KbCategory>lambdaQuery()
                .eq(KbCategory::getKbId, kbId)
                .orderByAsc(KbCategory::getSort)
                .orderByAsc(KbCategory::getId));

        Map<Long, CategoryNode> nodeMap = new LinkedHashMap<>();
        for (KbCategory category : categories) {
            nodeMap.put(category.getId(), toNode(category));
        }
        List<CategoryNode> roots = new ArrayList<>();
        for (KbCategory category : categories) {
            CategoryNode node = nodeMap.get(category.getId());
            CategoryNode parent = nodeMap.get(category.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CategoryNode create(CategorySaveRequest request) {
        if (request.getKbId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "kbId 不能为空");
        }
        KbKnowledgeBase kb = access.requireKb(request.getKbId());
        access.checkManageable(kb);

        Long parentId = request.getParentId() == null ? 0L : request.getParentId();
        if (parentId != 0L) {
            KbCategory parent = requireCategory(parentId);
            if (!parent.getKbId().equals(kb.getId())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "父分类不属于该知识库");
            }
        }

        KbCategory category = new KbCategory();
        category.setKbId(kb.getId());
        category.setName(request.getName().trim());
        category.setParentId(parentId);
        category.setSort(request.getSort() == null ? 0 : request.getSort());
        categoryMapper.insert(category);
        return toNode(category);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CategoryNode update(Long id, CategorySaveRequest request) {
        KbCategory category = requireCategory(id);
        KbKnowledgeBase kb = access.requireKb(category.getKbId());
        access.checkManageable(kb);

        Long parentId = request.getParentId() == null ? category.getParentId() : request.getParentId();
        if (parentId != 0L) {
            if (parentId.equals(id)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "父分类不能是自己");
            }
            KbCategory parent = requireCategory(parentId);
            if (!parent.getKbId().equals(category.getKbId())) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "父分类不属于该知识库");
            }
        }
        category.setName(request.getName().trim());
        category.setParentId(parentId);
        if (request.getSort() != null) {
            category.setSort(request.getSort());
        }
        categoryMapper.updateById(category);
        return toNode(category);
    }

    /** 删除分类：级联删子分类，相关文档的 category_id 置空 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        KbCategory category = requireCategory(id);
        KbKnowledgeBase kb = access.requireKb(category.getKbId());
        access.checkManageable(kb);

        List<KbCategory> all = categoryMapper.selectList(Wrappers.<KbCategory>lambdaQuery()
                .eq(KbCategory::getKbId, category.getKbId()));
        List<Long> toDelete = new ArrayList<>();
        collectChildren(all, id, toDelete);
        toDelete.add(id);

        docMapper.update(null, Wrappers.<KbDocument>lambdaUpdate()
                .set(KbDocument::getCategoryId, null)
                .in(KbDocument::getCategoryId, toDelete));
        categoryMapper.deleteByIds(toDelete);
        log.info("删除分类: id={}, 连带子分类 {} 个", id, toDelete.size() - 1);
    }

    private void collectChildren(List<KbCategory> all, Long parentId, List<Long> result) {
        for (KbCategory category : all) {
            if (parentId.equals(category.getParentId())) {
                result.add(category.getId());
                collectChildren(all, category.getId(), result);
            }
        }
    }

    private KbCategory requireCategory(Long id) {
        KbCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "分类不存在");
        }
        return category;
    }

    private CategoryNode toNode(KbCategory category) {
        CategoryNode node = new CategoryNode();
        node.setId(category.getId());
        node.setName(category.getName());
        node.setParentId(category.getParentId());
        node.setSort(category.getSort());
        return node;
    }
}
