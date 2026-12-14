package com.kb.platform.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kb.platform.agent.AgentTools;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.dto.AgentChatRequest;
import com.kb.platform.dto.AgentRecordVO;
import com.kb.platform.dto.PageResult;
import com.kb.platform.entity.KbAgentRecord;
import com.kb.platform.mapper.KbAgentRecordMapper;
import com.kb.platform.mapper.KbCategoryMapper;
import com.kb.platform.mapper.KbDocumentMapper;
import com.kb.platform.mapper.KbKnowledgeBaseMapper;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Agent 对话：LangChain4j AI Services + Function Calling，AI 可自动调用三个工具。
 * <p>SSE 事件：{type:token} / {type:tool,name,result} / {type:done} / {type:error}</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {

    private static final String SYSTEM_PROMPT = "你是企业知识库的智能助手，可以调用工具查询系统里的真实数据。"
            + "需要数据时先调用工具，再根据工具返回结果回答；不要编造工具没返回的内容。回答用中文，简洁有条理。"
            + "工具里用到的文档 id、分类 id，可以从用户话里拿，或先调用 listRecentDocs 获取。";
    private static final long SSE_TIMEOUT_MILLIS = 180_000L;

    private final StreamingChatModel streamingChatModel;
    private final KbDocumentMapper docMapper;
    private final KbCategoryMapper categoryMapper;
    private final KbKnowledgeBaseMapper kbMapper;
    private final KbAgentRecordMapper agentRecordMapper;
    private final KbAccessHelper access;
    private final ObjectMapper objectMapper;
    private final ThreadPoolTaskExecutor qaExecutor;
    private final RateLimiter rateLimiter;

    interface Assistant {
        @SystemMessage(SYSTEM_PROMPT)
        TokenStream chat(String message);
    }

    public SseEmitter chat(AgentChatRequest request) {
        Long userId = access.currentUserId();
        rateLimiter.check(userId, "agent", 20);
        boolean admin = access.isAdmin();
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> log.debug("Agent SSE 连接异常: {}", error.getMessage()));
        qaExecutor.execute(() -> run(request.getMessage(), userId, admin, emitter));
        return emitter;
    }

    private void run(String message, Long userId, boolean admin, SseEmitter emitter) {
        try {
            AgentTools agentTools = new AgentTools(docMapper, categoryMapper, kbMapper, userId, admin);
            Assistant assistant = AiServices.builder(Assistant.class)
                    .streamingChatModel(streamingChatModel)
                    .tools(agentTools)
                    // 最多 3 轮工具调用，避免模型无限调工具
                    .maxToolCallingRoundTrips(3)
                    .build();

            CountDownLatch latch = new CountDownLatch(1);
            StringBuilder answerBuf = new StringBuilder();
            List<Map<String, String>> toolCalls = new ArrayList<>();
            TokenStream stream = assistant.chat(message);
            stream.onPartialResponse(partial -> {
                        answerBuf.append(partial);
                        sendEvent(emitter, Map.of("type", "token", "content", partial));
                    })
                    .onToolExecuted(execution -> {
                        String name = execution.request().name();
                        String result = execution.result() == null ? "" : execution.result();
                        log.info("Agent 调用工具: {} 参数={}", name, execution.request().arguments());
                        String shortResult = result.length() <= 600 ? result : result.substring(0, 600) + "…";
                        toolCalls.add(Map.of("name", name, "result", shortResult));
                        sendEvent(emitter, Map.of("type", "tool", "name", name, "result", shortResult));
                    })
                    .onCompleteResponse(response -> {
                        saveRecord(userId, message, answerBuf.toString(), toolCalls);
                        sendEvent(emitter, Map.of("type", "done"));
                        emitter.complete();
                        latch.countDown();
                    })
                    .onError(error -> {
                        log.error("Agent 回答失败", error);
                        sendEvent(emitter, Map.of("type", "error", "message", "Agent 回答失败：" + error.getMessage()));
                        emitter.complete();
                        latch.countDown();
                    })
                    .start();

            if (!latch.await(SSE_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)) {
                sendEvent(emitter, Map.of("type", "error", "message", "Agent 回答超时"));
                emitter.complete();
            }
        } catch (BusinessException e) {
            sendEvent(emitter, Map.of("type", "error", "message", e.getMessage()));
            emitter.complete();
        } catch (Exception e) {
            log.error("Agent 处理异常", e);
            sendEvent(emitter, Map.of("type", "error", "message", "Agent 处理失败：" + e.getMessage()));
            emitter.complete();
        }
    }

    /** 保存一次完成的对话记录（仅本人可见） */
    private void saveRecord(Long userId, String question, String answer, List<Map<String, String>> tools) {
        try {
            KbAgentRecord record = new KbAgentRecord();
            record.setUserId(userId);
            record.setQuestion(question);
            record.setAnswer(answer);
            record.setTools(objectMapper.writeValueAsString(tools));
            agentRecordMapper.insert(record);
        } catch (Exception e) {
            log.warn("保存智能助手记录失败: {}", e.getMessage());
        }
    }

    /** 删除自己的一条智能助手记录 */
    public void deleteRecord(Long id) {
        KbAgentRecord record = agentRecordMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "记录不存在");
        }
        if (!record.getUserId().equals(access.currentUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权删除该记录");
        }
        agentRecordMapper.deleteById(id);
    }

    /** 当前登录用户自己的历史记录（分页、按时间倒序） */
    public PageResult<AgentRecordVO> records(long pageNum, long pageSize) {
        Long userId = access.currentUserId();
        Page<KbAgentRecord> page = new Page<>(pageNum, pageSize);
        Page<KbAgentRecord> result = agentRecordMapper.selectPage(page,
                Wrappers.<KbAgentRecord>lambdaQuery()
                        .eq(KbAgentRecord::getUserId, userId)
                        .orderByDesc(KbAgentRecord::getCreateTime));
        List<AgentRecordVO> list = result.getRecords().stream().map(record -> {
            AgentRecordVO vo = new AgentRecordVO();
            vo.setId(record.getId());
            vo.setQuestion(record.getQuestion());
            vo.setAnswer(record.getAnswer());
            vo.setCreateTime(record.getCreateTime());
            try {
                vo.setTools(record.getTools() == null
                        ? List.of()
                        : objectMapper.readValue(record.getTools(), new TypeReference<List<Map<String, String>>>() {
                        }));
            } catch (Exception e) {
                vo.setTools(List.of());
            }
            return vo;
        }).toList();
        return new PageResult<>(result.getTotal(), list);
    }

    private void sendEvent(SseEmitter emitter, Object payload) {
        try {
            emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(payload)));
        } catch (Exception e) {
            log.debug("SSE 发送失败: {}", e.getMessage());
        }
    }
}
