package com.example.novel_ai_service.Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import com.booklist.common.dto.BookMetaDTO;
import com.example.novel_ai_service.Service.IBookDigestService;
import com.example.novel_ai_service.Service.IKnowledgeIndexService;
import com.example.novel_ai_service.dto.BookDigestDTO;
import com.example.novel_ai_service.vector.KnowledgeIndexResult;

@ExtendWith(MockitoExtension.class)
class BookDigestControllerTest {

    @Mock
    private IBookDigestService bookDigestService;

    @Mock
    private IKnowledgeIndexService knowledgeIndexService;

    @InjectMocks
    private BookDigestController controller;

    @Test
    @DisplayName("POST /digest 先生成章节摘要，再汇总为结构化结果")
    void postDigestDelegatesToService() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "破云.txt", "text/plain", "第一章\n正文".getBytes(StandardCharsets.UTF_8));
        List<String> summaries = List.of("章摘要");
        BookDigestDTO digest = new BookDigestDTO();
        digest.setBookTitle("破云");
        when(bookDigestService.generateDigest(file, 3)).thenReturn(summaries);
        when(bookDigestService.buildBookDigest(summaries)).thenReturn(digest);

        BookDigestDTO result = controller.generateDigest(file, 3);

        assertSame(digest, result);
        verify(bookDigestService).generateDigest(file, 3);
        verify(bookDigestService).buildBookDigest(summaries);
    }

    @Test
    @DisplayName("POST /digest/index 依次调用 generateDigest、buildBookDigest、toBookMeta、indexDigest")
    void analyzeAndIndexRunsFullPipeline() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "破云.txt", "text/plain", "第一章\n正文".getBytes(StandardCharsets.UTF_8));
        List<String> summaries = List.of("章摘要");
        BookDigestDTO digest = new BookDigestDTO();
        digest.setBookTitle("破云");
        BookMetaDTO meta = new BookMetaDTO();
        meta.setTitle("破云");
        meta.setAuthor("淮上");
        KnowledgeIndexResult indexed = KnowledgeIndexResult.builder()
                .bookId(6L)
                .bookTitle("破云")
                .pointCount(7)
                .build();
        when(bookDigestService.generateDigest(file, null)).thenReturn(summaries);
        when(bookDigestService.buildBookDigest(summaries)).thenReturn(digest);
        when(bookDigestService.toBookMeta(summaries, digest)).thenReturn(meta);
        when(knowledgeIndexService.indexDigest(6L, digest)).thenReturn(indexed);

        BookMetaDTO result = controller.analyzeAndIndex(6L, file);

        assertSame(meta, result);
        verify(bookDigestService).generateDigest(file, null);
        verify(bookDigestService).buildBookDigest(summaries);
        verify(bookDigestService).toBookMeta(summaries, digest);
        verify(knowledgeIndexService).indexDigest(6L, digest);
    }

    @Test
    @DisplayName("GET /digest 在尚未生成时给出明确错误")
    void getDigestWhenMissing() {
        when(bookDigestService.loadStoredDigest("《破云》作者：淮上.txt")).thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> controller.getDigest("《破云》作者：淮上.txt"));

        assertTrue(exception.getMessage().contains("尚未生成"));
        verify(bookDigestService).loadStoredDigest("《破云》作者：淮上.txt");
    }

    @Test
    @DisplayName("GET 文件名为空时直接拒绝")
    void getDigestRejectsBlankFileName() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> controller.getDigest("  "));

        assertEquals("文件名不能为空", exception.getMessage());
        verify(bookDigestService, never()).loadStoredDigest(any());
    }

    @Test
    @DisplayName("GET 能返回已经落盘的摘要")
    void getDigestReturnsStored() {
        BookDigestDTO digest = new BookDigestDTO();
        digest.setBookTitle("破云");
        when(bookDigestService.loadStoredDigest("《破云》作者：淮上.txt")).thenReturn(Optional.of(digest));

        assertSame(digest, controller.getDigest("《破云》作者：淮上.txt"));
        verify(bookDigestService).loadStoredDigest(eq("《破云》作者：淮上.txt"));
    }
}
