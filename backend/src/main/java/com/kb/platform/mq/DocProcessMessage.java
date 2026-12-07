package com.kb.platform.mq;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 文档处理消息，队列 doc.process，消息体 JSON {"docId":123}。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocProcessMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long docId;
}
