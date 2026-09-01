package com.example.novel_ai_service.Service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;

import com.booklist.common.dto.BookMetaDTO;
import com.example.novel_ai_service.Service.Impl.BookAiServiceImpl;

@ExtendWith(MockitoExtension.class)
class BookAiServiceImplUnitTest {

    @Mock
    private ILLMService llmService;

    private BookAiServiceImpl bookAiService;

    @BeforeEach
    void setUp() {
        bookAiService = new BookAiServiceImpl(llmService);
        ReflectionTestUtils.setField(bookAiService, "promptResource",
                new ClassPathResource("prompts/book_autofill.md"));
        bookAiService.init();
    }

    @Test
    @DisplayName("大模型返回完整 JSON 时解析为 BookMetaDTO")
    void autoFillBookParsesValidJson() {
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn("""
                        {
                          "title": "诡秘之主",
                          "author": "爱潜水的乌贼",
                          "finishStatue": 1,
                          "description": "【剧情摘要】\\n克莱恩穿越成值夜者\\n\\n【人物关系】\\n克莱恩与塔罗会",
                          "notFound": false,
                          "tags": ["克苏鲁", "蒸汽朋克"]
                        }
                        """);

        BookMetaDTO result = bookAiService.autoFillBook("诡秘之主", "爱潜水的乌贼");

        assertEquals("诡秘之主", result.getTitle());
        assertEquals("爱潜水的乌贼", result.getAuthor());
        assertEquals(1, result.getFinishStatue());
        assertFalse(result.getNotFound());
        assertTrue(result.getDescription().contains("【剧情摘要】"));
        assertTrue(result.getDescription().contains("【人物关系】"));
        assertEquals(2, result.getTags().size());
        verify(llmService).generate(anyString(), anyString(), eq(true));
    }

    @Test
    @DisplayName("传入作者时会把作者约束写进 prompt")
    void autoFillBookPutsAuthorIntoPrompt() {
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn(validBookJson("盗墓笔记", "南派三叔"));

        bookAiService.autoFillBook("盗墓笔记", "南派三叔");

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmService).generate(anyString(), userPrompt.capture(), eq(true));
        assertTrue(userPrompt.getValue().contains("盗墓笔记"));
        assertTrue(userPrompt.getValue().contains("作者是：南派三叔"));
    }

    @Test
    @DisplayName("未传作者时使用同名书消歧 prompt")
    void autoFillBookUsesDefaultAuthorConstraint() {
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn(validBookJson("三体", "刘慈欣"));

        bookAiService.autoFillBook("三体");

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmService).generate(anyString(), userPrompt.capture(), eq(true));
        assertTrue(userPrompt.getValue().contains("如果存在同名小说"));
    }

    @Test
    @DisplayName("大模型判定 notFound 时向上抛出，供主服务感知查无此书")
    void autoFillBookThrowsWhenNotFound() {
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn("""
                        {
                          "notFound": true,
                          "title": null,
                          "author": null,
                          "finishStatue": null,
                          "description": null,
                          "tags": []
                        }
                        """);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> bookAiService.autoFillBook("不存在的天书123456"));

        assertTrue(exception.getMessage().contains("我没有搜索到关于"));
        assertTrue(exception.getMessage().contains("不存在的天书123456"));
    }

    @Test
    @DisplayName("大模型返回损坏 JSON 时降级为兜底草稿，避免服务雪崩")
    void autoFillBookFallsBackWhenJsonBroken() {
        when(llmService.generate(anyString(), anyString(), anyBoolean()))
                .thenReturn("AI 模块暂时无法响应");

        BookMetaDTO result = bookAiService.autoFillBook("任意书名");

        assertEquals("任意书名", result.getTitle());
        assertEquals("未知作者", result.getAuthor());
        assertEquals(0, result.getFinishStatue());
        assertTrue(result.getDescription().contains("【剧情摘要】"));
        assertEquals(List.of("其他"), result.getTags());
    }

    @Test
    @DisplayName("返回字段不完整时走兜底，而不是把半成品交给主服务")
    void autoFillBookFallsBackWhenFieldsIncomplete() {
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn("""
                        {
                          "notFound": false,
                          "title": "只有书名",
                          "author": null,
                          "finishStatue": 1,
                          "description": "【剧情摘要】\\n缺字段",
                          "tags": ["其他"]
                        }
                        """);

        BookMetaDTO result = bookAiService.autoFillBook("只有书名");

        assertEquals("只有书名", result.getTitle());
        assertEquals("未知作者", result.getAuthor());
        assertEquals(List.of("其他"), result.getTags());
    }

    private String validBookJson(String title, String author) {
        return """
                {
                  "title": "%s",
                  "author": "%s",
                  "finishStatue": 1,
                  "description": "【剧情摘要】\\n简介\\n\\n【人物关系】\\n关系",
                  "notFound": false,
                  "tags": ["标签"]
                }
                """.formatted(title, author);
    }
}
