package com.example.novel_ai_service.Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.novel_ai_service.Service.IBookDigestService;
import com.example.novel_ai_service.dto.BookDigestDTO;

@ExtendWith(MockitoExtension.class)
class BookDigestControllerTest {

    @Mock
    private IBookDigestService bookDigestService;

    @InjectMocks
    private BookDigestController controller;

    @Test
    @DisplayName("POST /digest 把文件名和 maxChapters 交给摘要服务")
    void postDigestDelegatesToService() {
        BookDigestDTO digest = new BookDigestDTO();
        digest.setBookTitle("破云");
        when(bookDigestService.generateDigest("《破云》作者：淮上.txt", 3)).thenReturn(digest);

        BookDigestDTO result = controller.generateDigest("《破云》作者：淮上.txt", 3);

        assertSame(digest, result);
        verify(bookDigestService).generateDigest("《破云》作者：淮上.txt", 3);
    }

    @Test
    @DisplayName("POST 不传文件名时由服务选择目录中的 txt")
    void postDigestAllowsNullFileName() {
        BookDigestDTO digest = new BookDigestDTO();
        when(bookDigestService.generateDigest(isNull(), isNull())).thenReturn(digest);

        assertSame(digest, controller.generateDigest(null, null));
        verify(bookDigestService).generateDigest(null, null);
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
