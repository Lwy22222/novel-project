package com.example.novel_ai_service.splitter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BookTextReaderTest {

    @Test
    @DisplayName("识别 UTF-16 LE BOM，这是《破云》源文件的实际编码")
    void decodesUtf16LeBom() {
        byte[] bom = new byte[] {(byte) 0xFF, (byte) 0xFE};
        byte[] body = "1、Chapter 1\n江停".getBytes(StandardCharsets.UTF_16LE);
        byte[] bytes = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, bytes, 0, bom.length);
        System.arraycopy(body, 0, bytes, bom.length, body.length);

        String text = BookTextReader.decode(bytes);

        assertTrue(text.contains("Chapter 1"));
        assertTrue(text.contains("江停"));
        assertTrue(!text.startsWith("\uFEFF"));
    }

    @Test
    @DisplayName("普通 UTF-8 文本原样读取")
    void decodesUtf8() {
        assertEquals("Chapter 1 正文", BookTextReader.decode("Chapter 1 正文".getBytes(StandardCharsets.UTF_8)));
    }
}
