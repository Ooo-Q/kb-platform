package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.AgentChatRequest;
import com.kb.platform.dto.AgentRecordVO;
import com.kb.platform.dto.PageResult;
import com.kb.platform.service.AgentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Agent 对话接口（Function Calling，SSE 流式）。
 */
@Tag(name = "Agent 工具调用")
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    @Operation(summary = "Agent 对话（SSE 流式）",
            description = "事件：{type:token} 文本片段、{type:tool,name,result} 工具调用、{type:done} 结束")
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@Valid @RequestBody AgentChatRequest request) {
        return agentService.chat(request);
    }

    @Operation(summary = "智能助手历史记录", description = "只返回当前登录用户自己的记录")
    @GetMapping("/records")
    public Result<PageResult<AgentRecordVO>> records(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum 最小为 1") long pageNum,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "pageSize 最小为 1")
            @Max(value = 100, message = "pageSize 最大为 100") long pageSize) {
        return Result.ok(agentService.records(pageNum, pageSize));
    }

    @Operation(summary = "删除智能助手记录", description = "只能删除自己的记录")
    @DeleteMapping("/records/{id}")
    public Result<Void> deleteRecord(@PathVariable Long id) {
        agentService.deleteRecord(id);
        return Result.ok("删除成功", null);
    }
}
