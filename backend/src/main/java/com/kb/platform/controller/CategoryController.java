package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.CategoryNode;
import com.kb.platform.dto.CategorySaveRequest;
import com.kb.platform.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 分类接口（树形）。
 */
@Tag(name = "分类")
@RestController
@RequestMapping("/api/category")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "分类树", description = "按 kbId 返回树形结构")
    @GetMapping
    public Result<List<CategoryNode>> tree(@RequestParam Long kbId) {
        return Result.ok(categoryService.tree(kbId));
    }

    @Operation(summary = "新增分类", description = "仅知识库 owner / ADMIN")
    @PostMapping
    public Result<CategoryNode> create(@Valid @RequestBody CategorySaveRequest request) {
        return Result.ok("新增成功", categoryService.create(request));
    }

    @Operation(summary = "编辑分类")
    @PutMapping("/{id}")
    public Result<CategoryNode> update(@PathVariable Long id, @Valid @RequestBody CategorySaveRequest request) {
        return Result.ok("保存成功", categoryService.update(id, request));
    }

    @Operation(summary = "删除分类", description = "级联删除子分类，相关文档的分类置空")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.ok("删除成功", null);
    }
}
