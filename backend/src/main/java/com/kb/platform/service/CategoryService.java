package com.kb.platform.service;

import com.kb.platform.dto.CategoryNode;
import com.kb.platform.dto.CategorySaveRequest;

import java.util.List;

/**
 * 分类服务（树形）。
 */
public interface CategoryService {

    List<CategoryNode> tree(Long kbId);

    CategoryNode create(CategorySaveRequest request);

    CategoryNode update(Long id, CategorySaveRequest request);

    void delete(Long id);
}
