package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.PageResult;
import com.kb.platform.dto.QaAskRequest;
import com.kb.platform.dto.QaRecordVO;
import com.kb.platform.dto.QaSearchRequest;
import com.kb.platform.dto.SearchChunkVO;
import com.kb.platform.service.RagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * AI 问答接口：SSE 流式回答 + 问答历史。
 */
@Tag(name = "AI 问答")
@RestController
@RequestMapping("/api/qa")
@RequiredArgsConstructor
@Validated
public class QaController {

    private final RagService ragService;

    @Operation(summary = "提问（SSE 流式）",
            description = "事件体 JSON：先多条 {type:token}，最后 {type:refs} 带引用出处，再 {type:done}")
    @PostMapping(value = "/ask", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter ask(@Valid @RequestBody QaAskRequest request) {
        return ragService.ask(request);
    }

    @Operation(summary = "向量检索", description = "只做语义检索返回片段，不做 LLM 生成；供 MCP / 外部集成使用")
    @PostMapping("/search")
    public Result<List<SearchChunkVO>> search(@Valid @RequestBody QaSearchRequest request) {
        return Result.ok(ragService.searchChunks(request));
    }

    @Operation(summary = "问答历史", description = "只返回当前登录用户自己的问答记录，管理员也不可查看他人记录")
    @GetMapping("/records")
    public Result<PageResult<QaRecordVO>> records(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum 最小为 1") long pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize 最小为 1")
            @Max(value = 100, message = "pageSize 最大为 100") long pageSize) {
        return Result.ok(ragService.records(pageNum, pageSize));
    }

    @Operation(summary = "删除问答记录", description = "只能删除自己的记录")
    @DeleteMapping("/records/{id}")
    public Result<Void> deleteRecord(@PathVariable Long id) {
        ragService.deleteRecord(id);
        return Result.ok("删除成功", null);
    }
}
