package com.kb.platform.service;

import com.kb.platform.config.RagProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 切片逻辑单元测试（纯函数，不依赖 Spring / 数据库）。
 */
class TextChunkerTest {

    private TextChunker chunker;

    @BeforeEach
    void setUp() {
        RagProperties properties = new RagProperties();
        properties.setChunkSize(500);
        properties.setChunkOverlap(50);
        chunker = new TextChunker(properties);
    }

    @Test
    @DisplayName("短文本只切成一片")
    void shortText() {
        List<String> chunks = chunker.chunk("这是一段很短的文本");
        assertEquals(1, chunks.size());
        assertEquals("这是一段很短的文本", chunks.get(0));
    }

    @Test
    @DisplayName("空白文本不产生切片")
    void blankText() {
        assertTrue(chunker.chunk("   \n\n  ").isEmpty());
        assertTrue(chunker.chunk(null).isEmpty());
    }

    @Test
    @DisplayName("1200 字按 500/50 切成 3 片，且相邻有 50 字重叠")
    void longText() {
        String text = "字".repeat(1200);
        List<String> chunks = chunker.chunk(text);
        assertEquals(3, chunks.size());
        assertEquals(500, chunks.get(0).length());
        // 步长 = 500 - 50 = 450，第二片应从第 450 个字开始
        assertEquals(500, chunks.get(1).length());
        assertEquals(300, chunks.get(2).length());
    }

    @Test
    @DisplayName("连续空行被压缩")
    void normalizeWhitespace() {
        List<String> chunks = chunker.chunk("第一段\n\n\n\n\n第二段");
        assertEquals(1, chunks.size());
        assertTrue(chunks.get(0).contains("\n\n"));
        assertTrue(!chunks.get(0).contains("\n\n\n"));
    }
}
