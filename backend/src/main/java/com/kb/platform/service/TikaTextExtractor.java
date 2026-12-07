package com.kb.platform.service;

import com.kb.platform.common.ResultCode;
import com.kb.platform.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Component;

import java.io.InputStream;

/**
 * 用 Apache Tika 把 PDF / Word / Markdown 解析成纯文本。
 */
@Slf4j
@Component
public class TikaTextExtractor {

    public String extract(InputStream inputStream) {
        try {
            AutoDetectParser parser = new AutoDetectParser();
            // -1 表示不限制输出长度
            BodyContentHandler handler = new BodyContentHandler(-1);
            Metadata metadata = new Metadata();
            parser.parse(inputStream, handler, metadata, new ParseContext());
            String text = handler.toString();
            log.info("Tika 解析完成: 类型={}, 字符数={}", metadata.get("Content-Type"), text.length());
            return text;
        } catch (Exception e) {
            log.error("Tika 解析失败", e);
            throw new BusinessException(ResultCode.SERVER_ERROR, "文档解析失败: " + e.getMessage());
        }
    }
}
