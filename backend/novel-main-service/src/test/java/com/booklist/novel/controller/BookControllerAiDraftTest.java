package com.booklist.novel.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.booklist.common.dto.BookMetaDTO;
import com.booklist.novel.common.result.Result;
import com.booklist.novel.service.IBookAiService;

@ExtendWith(MockitoExtension.class)
class BookControllerAiDraftTest {

    @Mock
    private IBookAiService iBookAiService;

    @Test
    @DisplayName("GET /books/ai-draft 成功时封装为 Result.success")
    void getAiDraftWrapsSuccessResult() {
        BookController bookController = new BookController(null, null, null, iBookAiService);

        BookMetaDTO draft = new BookMetaDTO();
        draft.setTitle("盗墓笔记");
        draft.setAuthor("南派三叔");
        draft.setTags(List.of("盗墓", "冒险"));

        when(iBookAiService.getAiDraft("盗墓笔记", "南派三叔")).thenReturn(draft);

        Result result = bookController.getAiDraft("盗墓笔记", "南派三叔");

        assertEquals(200, result.getCode());
        assertEquals("成功", result.getMessage());
        assertSame(draft, result.getData());
        verify(iBookAiService).getAiDraft("盗墓笔记", "南派三叔");
    }
}
