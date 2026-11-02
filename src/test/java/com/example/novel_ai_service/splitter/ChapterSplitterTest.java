package com.example.novel_ai_service.splitter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import com.example.novel_ai_service.model.ChapterText;

class ChapterSplitterTest {

    private static final String SAMPLE = """
            《测试小说》作者：某人

            1、Chapter 1 开端
            主角上山学艺。

            2、Chapter 2 发展
            主角遇见对手。

            Chapter 3
            高潮对决开始。

            chapter 4
            主角获胜，全员 HE。
            """;

    @Test
    @DisplayName("能识别带序号、标准以及小写三种 Chapter 标题")
    void splitsThreeHeaderStyles() {
        List<ChapterText> chapters = ChapterSplitter.split(SAMPLE);

        assertEquals(4, chapters.size());
        assertEquals(1, chapters.get(0).getIndex());
        assertEquals(1, chapters.get(0).getChapterNo());
        assertTrue(chapters.get(0).getContent().contains("上山学艺"));
        assertEquals(3, chapters.get(2).getChapterNo());
        assertEquals("Chapter 3", chapters.get(2).getTitle());
        assertEquals(4, chapters.get(3).getChapterNo());
        assertTrue(chapters.get(3).getContent().contains("HE"));
    }

    @Test
    @DisplayName("没有章节标题时把整篇当作一章，避免后续流程空转")
    void treatsWholeFileAsOneChapterWhenNoHeaders() {
        List<ChapterText> chapters = ChapterSplitter.split("这是一段没有标题的正文。");

        assertEquals(1, chapters.size());
        assertEquals("全文", chapters.get(0).getTitle());
        assertEquals("这是一段没有标题的正文。", chapters.get(0).getContent());
    }

    @Test
    @DisplayName("空文本返回空列表")
    void emptyTextReturnsEmptyList() {
        assertTrue(ChapterSplitter.split("   ").isEmpty());
        assertTrue(ChapterSplitter.split(null).isEmpty());
    }

    @Test
    @DisplayName("能从正文和文件名中提取《书名》")
    void extractsTitleFromTextAndFileName() {
        assertEquals("测试小说", ChapterSplitter.extractBookTitle("ignore.txt", SAMPLE));
        assertEquals("破云", ChapterSplitter.extractBookTitle("《破云》作者：淮上.txt", ""));
        assertEquals("plain", ChapterSplitter.extractBookTitle("plain.txt", ""));
    }

    @Test
    @DisplayName("不把卷末说明或作者注误判为章节")
    void ignoresVolumeAndAuthorNotes() {
        String text = """
                1、Chapter 1 ...
                正文A
                第一卷快结束啦
                作者有话要说：谢谢大家
                2、Chapter 2 ...
                正文B
                """;

        List<ChapterText> chapters = ChapterSplitter.split(text);

        assertEquals(2, chapters.size());
        assertTrue(chapters.get(0).getContent().contains("第一卷快结束啦"));
        assertTrue(chapters.get(0).getContent().contains("作者有话要说"));
    }

    @Test
    @EnabledIf("realPoyunExists")
    @DisplayName("真实《破云》TXT 能按章切开")
    void splitsRealPoyunFile() throws Exception {
        String text = BookTextReader.read(poyunPath());
        List<ChapterText> chapters = ChapterSplitter.split(text);

        assertTrue(chapters.size() >= 140, "实际切出章节数: " + chapters.size());
        assertEquals("破云", ChapterSplitter.extractBookTitle(poyunPath().getFileName().toString(), text));
        assertTrue(chapters.stream().anyMatch(c -> c.getContent().contains("江停")));
    }

    static boolean realPoyunExists() {
        return Files.isRegularFile(poyunPath());
    }

    private static Path poyunPath() {
        return Path.of(System.getProperty("user.dir"))
                .resolve("data/book/《破云》作者：淮上.txt")
                .normalize();
    }
}
