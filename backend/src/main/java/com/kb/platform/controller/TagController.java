package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.TagSaveRequest;
import com.kb.platform.dto.TagVO;
import com.kb.platform.service.TagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 标签接口。
 */
@Tag(name = "标签")
@RestController
@RequestMapping("/api/tag")
@RequiredArgsConstructor
public class TagController {

    private final TagService tagService;

    @Operation(summary = "标签列表")
    @GetMapping
    public Result<List<TagVO>> list() {
        return Result.ok(tagService.list());
    }

    @Operation(summary = "新增标签")
    @PostMapping
    public Result<TagVO> create(@Valid @RequestBody TagSaveRequest request) {
        return Result.ok("新增成功", tagService.create(request));
    }

    @Operation(summary = "删除标签", description = "同时删除文档-标签关联")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        tagService.delete(id);
        return Result.ok("删除成功", null);
    }
}
