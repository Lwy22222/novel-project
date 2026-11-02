package com.booklist.novel.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.booklist.common.dto.BookMetaDTO;
import com.booklist.common.feign.IAiBookClient;
import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.mapper.BookMapper;

@ExtendWith(MockitoExtension.class)
class BookAiServiceImplTest {

    @Mock
    private IAiBookClient aiClient;

    @Mock
    private BookMapper bookMapper;

    @InjectMocks
    private BookAiServiceImpl bookAiService;

    @BeforeEach
    void setUp() {
        BaseContext.setCurrentId(1001L);
    }

    @AfterEach
    void tearDown() {
        BaseContext.removeCurrentId();
    }

    @Test
    @DisplayName("未登录时不能拉取 AI 草稿")
    void getAiDraftRejectsMissingUser() {
        BaseContext.removeCurrentId();

        BussinessException exception = assertThrows(
                BussinessException.class,
                () -> bookAiService.getAiDraft("诡秘之主", "爱潜水的乌贼"));

        assertEquals(ResultCode.USER_NOT_EXISTS, exception.getResultCode());
        verify(aiClient, never()).generateDraft(any(), any());
    }

    @Test
    @DisplayName("游客（负数 userId）不能拉取 AI 草稿")
    void getAiDraftRejectsGuestUser() {
        BaseContext.setCurrentId(-1L);

        BussinessException exception = assertThrows(
                BussinessException.class,
                () -> bookAiService.getAiDraft("诡秘之主", null));

        assertEquals(ResultCode.USER_NOT_EXISTS, exception.getResultCode());
        verify(aiClient, never()).generateDraft(any(), any());
    }

    @Test
    @DisplayName("书已存在时不再调用 AI 服务")
    void getAiDraftRejectsDuplicateBook() {
        when(bookMapper.selectOne(any(Wrapper.class))).thenReturn(new BookInfo("诡秘之主", "爱潜水的乌贼"));

        BussinessException exception = assertThrows(
                BussinessException.class,
                () -> bookAiService.getAiDraft("诡秘之主", "爱潜水的乌贼"));

        assertEquals(ResultCode.REPEAT_BOOK, exception.getResultCode());
        verify(aiClient, never()).generateDraft(any(), any());
    }

    @Test
    @DisplayName("书不存在时通过 Feign 向 AI 服务拉取草稿")
    void getAiDraftCallsFeignWhenBookMissing() {
        BookMetaDTO draft = new BookMetaDTO();
        draft.setTitle("诡秘之主");
        draft.setAuthor("爱潜水的乌贼");
        draft.setFinishStatue(1);
        draft.setDescription("【剧情摘要】\n克莱恩穿越\n\n【人物关系】\n塔罗会");
        draft.setTags(List.of("克苏鲁", "穿越"));

        when(bookMapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(aiClient.generateDraft(eq("诡秘之主"), eq("爱潜水的乌贼"))).thenReturn(draft);

        BookMetaDTO result = bookAiService.getAiDraft("诡秘之主", "爱潜水的乌贼");

        assertSame(draft, result);
        assertEquals("诡秘之主", result.getTitle());
        verify(aiClient).generateDraft("诡秘之主", "爱潜水的乌贼");
    }
}
