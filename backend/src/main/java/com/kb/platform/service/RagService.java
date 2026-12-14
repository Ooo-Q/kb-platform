package com.kb.platform.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.config.RagProperties;
import com.kb.platform.dto.PageResult;
import com.kb.platform.dto.QaAskRequest;
import com.kb.platform.dto.QaRecordVO;
import com.kb.platform.dto.QaRefVO;
import com.kb.platform.dto.QaSearchRequest;
import com.kb.platform.dto.SearchChunkVO;
import com.kb.platform.entity.KbDocument;
import com.kb.platform.entity.KbQaRecord;
import com.kb.platform.mapper.KbDocumentMapper;
import com.kb.platform.mapper.KbQaRecordMapper;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * RAG 问答：检索 top-k → 拼 Prompt → DeepSeek 流式回答 → 引用出处 → 入库。
 * <p>SSE 事件体都是 JSON：{"type":"token","content":"..."} / {"type":"refs","refs":[...]} / {"type":"done"}</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagService {

    private static final String SYSTEM_PROMPT = "你是企业知识库助手。只能根据下面提供的资料回答问题，不要编造资料里没有的内容。"
            + "如果资料里没有答案，就直接回答“根据现有资料无法回答这个问题”。回答用中文，条理清晰，必要时标注引用的资料编号。";
    private static final long SSE_TIMEOUT_MILLIS = 180_000L;

    private final RagProperties ragProperties;
    private final EmbeddingClient embeddingClient;
    private final MilvusVectorService milvusVectorService;
    private final KbDocumentMapper docMapper;
    private final KbQaRecordMapper qaRecordMapper;
    private final KbAccessHelper access;
    private final ObjectMapper objectMapper;
    private final ThreadPoolTaskExecutor qaExecutor;
    private final StreamingChatModel chatModel;
    private final RateLimiter rateLimiter;

    /** 发起提问，立即返回 SseEmitter，实际生成在独立线程里跑 */
    public SseEmitter ask(QaAskRequest request) {
        Long userId = access.currentUserId();
        rateLimiter.check(userId, "qa", 20);
        // kbId 为空表示"全库问答"，不需要校验单个知识库
        if (request.getKbId() != null) {
            access.checkVisible(access.requireKb(request.getKbId()));
        }
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> log.debug("SSE 连接异常: {}", error.getMessage()));
        qaExecutor.execute(() -> streamAnswer(request, userId, emitter));
        return emitter;
    }

    private void streamAnswer(QaAskRequest request, Long userId, SseEmitter emitter) {
        StringBuilder answer = new StringBuilder();
        List<QaRefVO> refs = new ArrayList<>();
        try {
            refs.addAll(retrieve(request));
            String prompt = buildPrompt(request.getQuestion(), refs);
            List<ChatMessage> messages = List.of(
                    SystemMessage.from(SYSTEM_PROMPT),
                    UserMessage.from(prompt));

            CountDownLatch latch = new CountDownLatch(1);
            chatModel.chat(messages, new StreamingChatResponseHandler() {
                @Override
                public void onPartialResponse(String partialResponse) {
                    answer.append(partialResponse);
                    sendEvent(emitter, Map.of("type", "token", "content", partialResponse));
                }

                @Override
                public void onCompleteResponse(ChatResponse completeResponse) {
                    try {
                        sendEvent(emitter, Map.of("type", "refs", "refs", refs));
                        saveRecord(userId, request, answer.toString(), refs);
                        sendEvent(emitter, Map.of("type", "done"));
                    } finally {
                        emitter.complete();
                        latch.countDown();
                    }
                }

                @Override
                public void onError(Throwable error) {
                    log.error("AI 流式回答失败", error);
                    try {
                        sendEvent(emitter, Map.of("type", "error",
                                "message", "AI 回答失败：" + error.getMessage()));
                        if (answer.length() > 0) {
                            saveRecord(userId, request, answer.toString(), refs);
                        }
                    } finally {
                        emitter.complete();
                        latch.countDown();
                    }
                }
            });

            if (!latch.await(SSE_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)) {
                sendEvent(emitter, Map.of("type", "error", "message", "AI 回答超时"));
                emitter.complete();
            }
        } catch (BusinessException e) {
            sendEvent(emitter, Map.of("type", "error", "message", e.getMessage()));
            emitter.complete();
        } catch (Exception e) {
            log.error("问答过程异常", e);
            sendEvent(emitter, Map.of("type", "error", "message", "问答失败：" + e.getMessage()));
            emitter.complete();
        }
    }

    /** 向量检索 + 组装引用出处 */
    private List<QaRefVO> retrieve(QaAskRequest request) {
        List<Long> docIdFilter = null;
        if (request.getKbId() != null) {
            docIdFilter = docMapper.selectList(Wrappers.<KbDocument>lambdaQuery()
                            .eq(KbDocument::getKbId, request.getKbId()))
                    .stream()
                    .map(KbDocument::getId)
                    .toList();
        }
        float[] queryVector = embeddingClient.embed(request.getQuestion());
        List<MilvusVectorService.SearchHit> hits = milvusVectorService.search(
                queryVector, ragProperties.getTopK(), docIdFilter);
        if (hits.isEmpty()) {
            return List.of();
        }

        List<Long> docIds = hits.stream().map(MilvusVectorService.SearchHit::docId).distinct().toList();
        Map<Long, String> titleMap = new HashMap<>();
        for (KbDocument doc : docMapper.selectBatchIds(docIds)) {
            titleMap.put(doc.getId(), doc.getTitle());
        }
        List<QaRefVO> refs = new ArrayList<>();
        for (MilvusVectorService.SearchHit hit : hits) {
            refs.add(new QaRefVO(hit.docId(), titleMap.getOrDefault(hit.docId(), "未知文档"),
                    snippet(hit.content())));
        }
        log.info("RAG 检索命中 {} 条, top score={}", hits.size(), hits.get(0).score());
        return refs;
    }

    /**
     * 纯向量检索（不做 LLM 生成），供 MCP / 外部集成使用。
     * <p>复用与 RAG 相同的 embedding + Milvus 检索链路，只是换了个出口。</p>
     */
    public List<SearchChunkVO> searchChunks(QaSearchRequest request) {
        Long userId = access.currentUserId();
        rateLimiter.check(userId, "search", 60);
        if (request.getKbId() != null) {
            access.checkVisible(access.requireKb(request.getKbId()));
        }
        List<Long> docIdFilter = null;
        if (request.getKbId() != null) {
            docIdFilter = docMapper.selectList(Wrappers.<KbDocument>lambdaQuery()
                            .eq(KbDocument::getKbId, request.getKbId()))
                    .stream()
                    .map(KbDocument::getId)
                    .toList();
        }
        int topK = request.getTopK() == null ? ragProperties.getTopK() : request.getTopK();
        float[] queryVector = embeddingClient.embed(request.getQuery());
        List<MilvusVectorService.SearchHit> hits = milvusVectorService.search(queryVector, topK, docIdFilter);
        if (hits.isEmpty()) {
            return List.of();
        }
        List<Long> docIds = hits.stream().map(MilvusVectorService.SearchHit::docId).distinct().toList();
        Map<Long, String> titleMap = new HashMap<>();
        for (KbDocument doc : docMapper.selectBatchIds(docIds)) {
            titleMap.put(doc.getId(), doc.getTitle());
        }
        List<SearchChunkVO> chunks = new ArrayList<>(hits.size());
        for (MilvusVectorService.SearchHit hit : hits) {
            chunks.add(new SearchChunkVO(hit.docId(), titleMap.getOrDefault(hit.docId(), "未知文档"),
                    hit.chunkIndex(), snippet(hit.content()), hit.score()));
        }
        log.info("向量检索命中 {} 条，topK={}", chunks.size(), topK);
        return chunks;
    }

    private String buildPrompt(String question, List<QaRefVO> refs) {
        StringBuilder builder = new StringBuilder();
        if (refs.isEmpty()) {
            builder.append("（资料为空）\n\n");
        } else {
            for (int i = 0; i < refs.size(); i++) {
                QaRefVO ref = refs.get(i);
                builder.append("【资料").append(i + 1).append("】《").append(ref.getTitle()).append("》\n")
                        .append(ref.getSnippet()).append("\n\n");
            }
        }
        builder.append("问题：").append(question);
        return builder.toString();
    }

    private void saveRecord(Long userId, QaAskRequest request, String answer, List<QaRefVO> refs) {
        try {
            KbQaRecord record = new KbQaRecord();
            record.setUserId(userId);
            record.setKbId(request.getKbId());
            record.setQuestion(request.getQuestion());
            record.setAnswer(answer);
            record.setRefs(objectMapper.writeValueAsString(refs));
            qaRecordMapper.insert(record);
        } catch (Exception e) {
            log.warn("保存问答记录失败: {}", e.getMessage());
        }
    }

    /** 问答历史：只返回当前登录用户自己的记录（管理员也不越权查看他人提问） */
    /** 删除自己的一条问答记录 */
    public void deleteRecord(Long id) {
        KbQaRecord record = qaRecordMapper.selectById(id);
        if (record == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "记录不存在");
        }
        if (!record.getUserId().equals(access.currentUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权删除该记录");
        }
        qaRecordMapper.deleteById(id);
    }

    public PageResult<QaRecordVO> records(long pageNum, long pageSize) {
        Page<KbQaRecord> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<KbQaRecord>lambdaQuery()
                .eq(KbQaRecord::getUserId, access.currentUserId())
                .orderByDesc(KbQaRecord::getCreateTime);
        Page<KbQaRecord> result = qaRecordMapper.selectPage(page, wrapper);
        List<QaRecordVO> list = new ArrayList<>(result.getRecords().size());
        for (KbQaRecord record : result.getRecords()) {
            QaRecordVO vo = new QaRecordVO();
            vo.setId(record.getId());
            vo.setKbId(record.getKbId());
            vo.setQuestion(record.getQuestion());
            vo.setAnswer(record.getAnswer());
            vo.setCreateTime(record.getCreateTime());
            try {
                vo.setRefs(record.getRefs() == null ? List.of()
                        : objectMapper.readValue(record.getRefs(),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, QaRefVO.class)));
            } catch (Exception e) {
                vo.setRefs(List.of());
            }
            list.add(vo);
        }
        return new PageResult<>(result.getTotal(), list);
    }

    private void sendEvent(SseEmitter emitter, Object payload) {
        try {
            emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(payload)));
        } catch (Exception e) {
            log.debug("SSE 发送失败: {}", e.getMessage());
        }
    }

    private String snippet(String content) {
        if (content == null) {
            return "";
        }
        String normalized = content.replaceAll("\\s+", " ").trim();
        return normalized.length() <= 120 ? normalized : normalized.substring(0, 120) + "…";
    }
}
