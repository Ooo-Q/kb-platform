package com.kb.platform.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * 发送文档处理消息（默认交换机，routingKey = 队列名）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocProcessPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publish(Long docId) {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.DOC_PROCESS_QUEUE, new DocProcessMessage(docId));
            log.info("已发送文档处理消息: docId={}", docId);
        } catch (Exception e) {
            log.error("发送文档处理消息失败: docId={}", docId, e);
        }
    }
}
