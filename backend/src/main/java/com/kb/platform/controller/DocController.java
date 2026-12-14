package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.DocUpdateRequest;
import com.kb.platform.dto.DocVO;
import com.kb.platform.dto.PageResult;
import com.kb.platform.service.DocService;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 文档接口：上传 / 列表 / 详情 / 编辑 / 删除 / 搜索。
 */
@Tag(name = "文档")
@RestController
@RequestMapping("/api/doc")
@RequiredArgsConstructor
@Validated
public class DocController {

    private final DocService docService;

    @Operation(summary = "上传文档", description = "multipart：file + kbId（必填）+ categoryId（可空）+ tags（可空，逗号分隔）")
    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public Result<DocVO> upload(@RequestPart("file") MultipartFile file,
                                @RequestParam("kbId") Long kbId,
                                @RequestParam(required = false) Long categoryId,
                                @RequestParam(required = false) String tags,
            @RequestParam(required = false) String title) {
        return Result.ok("上传成功", docService.upload(file, kbId, categoryId, tags, title));
    }

    @Operation(summary = "文档分页列表", description = "可按 kbId / categoryId / keyword 过滤")
    @GetMapping
    public Result<PageResult<DocVO>> list(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum 最小为 1") long pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize 最小为 1")
            @Max(value = 100, message = "pageSize 最大为 100") long pageSize,
            @RequestParam(required = false) Long kbId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean mine) {
        return Result.ok(docService.page(pageNum, pageSize, kbId, categoryId, status, keyword, mine));
    }

    @Operation(summary = "关键词搜索", description = "标题 + 内容（MySQL LIKE，不做语义搜索）")
    @GetMapping("/search")
    public Result<List<DocVO>> search(@RequestParam String keyword) {
        return Result.ok(docService.search(keyword));
    }

    @Operation(summary = "文档详情", description = "含纯文本预览与预签名下载地址")
    @GetMapping("/{id}")
    public Result<DocVO> detail(@PathVariable Long id) {
        return Result.ok(docService.detail(id));
    }

    @Operation(summary = "编辑文档", description = "标题 / 分类 / 标签；上传者或知识库 owner 或 ADMIN")
    @PutMapping("/{id}")
    public Result<DocVO> update(@PathVariable Long id, @Valid @RequestBody DocUpdateRequest request) {
        return Result.ok("保存成功", docService.update(id, request));
    }

    @Operation(summary = "删除文档", description = "级联删除标签关联与对象存储文件（切片/向量阶段 4 补）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        docService.delete(id);
        return Result.ok("删除成功", null);
    }
}
