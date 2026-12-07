package com.kb.platform.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 配置：文档处理队列 doc.process（持久化，JSON 消息体）。
 */
@Configuration
public class RabbitConfig {

    public static final String DOC_PROCESS_QUEUE = "doc.process";

    @Bean
    public Queue docProcessQueue() {
        return QueueBuilder.durable(DOC_PROCESS_QUEUE).build();
    }

    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
