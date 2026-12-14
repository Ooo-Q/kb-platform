package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.KbSaveRequest;
import com.kb.platform.dto.KbVO;
import com.kb.platform.dto.PageResult;
import com.kb.platform.service.KbService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 知识库接口（登录即可；私有库仅 owner / ADMIN 可见）。
 */
@Tag(name = "知识库")
@RestController
@RequestMapping("/api/kb")
@RequiredArgsConstructor
@Validated
public class KbController {

    private final KbService kbService;

    @Operation(summary = "知识库列表", description = "公开库 + 自己的私有库（ADMIN 看全部）")
    @GetMapping
    public Result<PageResult<KbVO>> list(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum 最小为 1") long pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize 最小为 1")
            @Max(value = 100, message = "pageSize 最大为 100") long pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean mine) {
        return Result.ok(kbService.list(pageNum, pageSize, keyword, mine));
    }

    @Operation(summary = "知识库详情")
    @GetMapping("/{id}")
    public Result<KbVO> detail(@PathVariable Long id) {
        return Result.ok(kbService.detail(id));
    }

    @Operation(summary = "创建知识库")
    @PostMapping
    public Result<KbVO> create(@Valid @RequestBody KbSaveRequest request) {
        return Result.ok("创建成功", kbService.create(request));
    }

    @Operation(summary = "编辑知识库", description = "仅 owner / ADMIN")
    @PutMapping("/{id}")
    public Result<KbVO> update(@PathVariable Long id, @Valid @RequestBody KbSaveRequest request) {
        return Result.ok("保存成功", kbService.update(id, request));
    }

    @Operation(summary = "删除知识库", description = "级联删除其分类与文档（含对象存储文件）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        kbService.delete(id);
        return Result.ok("删除成功", null);
    }
}
