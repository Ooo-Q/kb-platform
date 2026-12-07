package com.kb.platform.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import com.kb.platform.config.EmbeddingProperties;
import com.kb.platform.config.RagProperties;
import com.kb.platform.entity.KbChunk;
import com.kb.platform.entity.KbDocument;
import com.kb.platform.mapper.KbChunkMapper;
import com.kb.platform.mapper.KbDocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档异步处理：Tika 解析 → 切片 → BGE-M3 向量化 → 写 Milvus → 更新状态。
 * <p>状态机：0=处理中 → 1=已完成 / 2=失败。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentProcessService {

    private static final int STATUS_PROCESSING = 0;
    private static final int STATUS_DONE = 1;
    private static final int STATUS_FAILED = 2;

    private final KbDocumentMapper docMapper;
    private final KbChunkMapper chunkMapper;
    private final MinioStorageService storage;
    private final TikaTextExtractor textExtractor;
    private final TextChunker textChunker;
    private final EmbeddingClient embeddingClient;
    private final MilvusVectorService milvusVectorService;
    private final EmbeddingProperties embeddingProperties;
    private final RagProperties ragProperties;

    public void process(Long docId) {
        KbDocument doc = docMapper.selectById(docId);
        if (doc == null) {
            log.warn("文档不存在或已删除，跳过: docId={}", docId);
            return;
        }
        updateStatus(doc, STATUS_PROCESSING);
        try {
            String text;
            try (InputStream inputStream = storage.download(doc.getFilePath())) {
                text = textExtractor.extract(inputStream);
            }

            List<String> chunks = textChunker.chunk(text);
            if (chunks.isEmpty()) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "未从文档中解析出文本");
            }

            // 幂等：重复消费时先清掉旧切片与旧向量
            milvusVectorService.deleteByDocId(docId);
            chunkMapper.delete(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocId, docId));

            List<KbChunk> rows = new ArrayList<>(chunks.size());
            for (int i = 0; i < chunks.size(); i++) {
                KbChunk chunk = new KbChunk();
                chunk.setDocId(docId);
                chunk.setChunkIndex(i);
                chunk.setContent(chunks.get(i));
                chunkMapper.insert(chunk);
                chunk.setVectorId(String.valueOf(chunk.getId()));
                rows.add(chunk);
            }

            int batchSize = Math.max(1, embeddingProperties.getBatchSize());
            List<MilvusVectorService.MilvusChunk> vectors = new ArrayList<>(chunks.size());
            for (int start = 0; start < rows.size(); start += batchSize) {
                int end = Math.min(rows.size(), start + batchSize);
                List<String> texts = new ArrayList<>(end - start);
                for (KbChunk row : rows.subList(start, end)) {
                    texts.add(row.getContent());
                }
                float[][] embeddings = embeddingClient.embedBatch(texts);
                for (int i = 0; i < end - start; i++) {
                    KbChunk row = rows.get(start + i);
                    vectors.add(new MilvusVectorService.MilvusChunk(
                            row.getId(), docId, row.getChunkIndex(), row.getContent(), embeddings[i]));
                }
            }
            milvusVectorService.insert(vectors);
            // 等向量真正可检索再标"已完成"，避免用户刚上传就提问检索不到
            boolean visible = milvusVectorService.awaitVisible(docId, rows.size(), 10_000L);
            if (!visible) {
                log.warn("向量写入后 10 秒内未全部可见，docId={}, 期望={}", docId, rows.size());
            }

            doc.setStatus(STATUS_DONE);
            doc.setChunkCount(rows.size());
            doc.setContent(text);
            docMapper.updateById(doc);
            log.info("文档处理完成: docId={}, 切片={}, 切片大小={}, 重叠={}", docId, rows.size(),
                    ragProperties.getChunkSize(), ragProperties.getChunkOverlap());
        } catch (Exception e) {
            log.error("文档处理失败: docId={}", docId, e);
            doc.setStatus(STATUS_FAILED);
            docMapper.updateById(doc);
        }
    }

    private void updateStatus(KbDocument doc, int status) {
        doc.setStatus(status);
        docMapper.updateById(doc);
    }
}
