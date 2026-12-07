package com.kb.platform.mq;

import com.kb.platform.service.DocumentProcessService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 文档处理消费者：解析 → 切片 → 向量化 → 写 Milvus → 更新状态。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocProcessConsumer {

    private final DocumentProcessService documentProcessService;

    @RabbitListener(queues = RabbitConfig.DOC_PROCESS_QUEUE)
    public void onMessage(DocProcessMessage message) {
        if (message == null || message.getDocId() == null) {
            log.warn("收到空的文档处理消息，忽略");
            return;
        }
        log.info("开始处理文档: docId={}", message.getDocId());
        documentProcessService.process(message.getDocId());
    }
}
