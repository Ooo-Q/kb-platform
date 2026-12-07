package com.kb.platform.service;

import com.kb.platform.config.RagProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 文本切片：默认每片 500 字、相邻重叠 50 字（SPEC）。
 */
@Component
@RequiredArgsConstructor
public class TextChunker {

    private final RagProperties ragProperties;

    public List<String> chunk(String text) {
        List<String> result = new ArrayList<>();
        if (text == null) {
            return result;
        }
        String normalized = text.replace("\r\n", "\n")
                .replaceAll("[\\t\\x0B\\f]+", " ")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
        if (normalized.isEmpty()) {
            return result;
        }

        int size = Math.max(50, ragProperties.getChunkSize());
        int overlap = Math.max(0, Math.min(ragProperties.getChunkOverlap(), size / 2));
        int step = Math.max(1, size - overlap);

        for (int start = 0; start < normalized.length(); start += step) {
            int end = Math.min(normalized.length(), start + size);
            String chunk = normalized.substring(start, end).trim();
            if (!chunk.isEmpty()) {
                result.add(chunk);
            }
            if (end >= normalized.length()) {
                break;
            }
        }
        return result;
    }
}
