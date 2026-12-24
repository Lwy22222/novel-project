package com.example.novel_ai_service.Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.booklist.common.dto.BookMetaDTO;
import com.booklist.common.feign.IAiBookClient;
import com.example.novel_ai_service.Service.IBookAiService;

@ExtendWith(MockitoExtension.class)
class BookAiServiceControllerTest {

    @Mock
    private IBookAiService bookAiService;

    @InjectMocks
    private BookAiServiceController controller;

    @Test
    @DisplayName("控制器路径与 Feign 契约保持一致，主服务才能调通")
    void controllerPathMatchesFeignContract() throws Exception {
        RequestMapping classMapping = BookAiServiceController.class.getAnnotation(RequestMapping.class);
        Method controllerMethod = BookAiServiceController.class.getMethod(
                "autoFillBookGet", String.class, String.class);
        GetMapping methodMapping = controllerMethod.getAnnotation(GetMapping.class);

        Method feignMethod = IAiBookClient.class.getMethod("generateDraft", String.class, String.class);
        GetMapping feignMapping = feignMethod.getAnnotation(GetMapping.class);

        String controllerPath = classMapping.value()[0] + methodMapping.value()[0];
        assertEquals("/api/v1/book-ai/autofill", controllerPath);
        assertEquals(controllerPath, feignMapping.value()[0]);
    }

    @Test
    @DisplayName("书名为空时直接拒绝，不调用补全服务")
    void autoFillRejectsBlankBookName() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> controller.autoFillBookGet("  ", "作者"));

        assertEquals("书名不能为空", exception.getMessage());
        verify(bookAiService, never()).autoFillBook(any(String.class), any());
    }

    @Test
    @DisplayName("正常请求会去掉书名首尾空格并返回 DTO")
    void autoFillDelegatesToService() {
        BookMetaDTO draft = new BookMetaDTO();
        draft.setTitle("三体");
        when(bookAiService.autoFillBook("三体", "刘慈欣")).thenReturn(draft);

        BookMetaDTO result = controller.autoFillBookGet("  三体  ", "刘慈欣");

        assertSame(draft, result);
        verify(bookAiService).autoFillBook("三体", "刘慈欣");
    }

    @Test
    @DisplayName("查无此书的业务异常会原样抛出")
    void autoFillPropagatesNotFound() {
        when(bookAiService.autoFillBook("天书", null))
                .thenThrow(new RuntimeException("抱歉，我没有搜索到关于《天书》的真实图书信息，已及时终止补全！"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> controller.autoFillBookGet("天书", null));

        assertTrue(exception.getMessage().contains("我没有搜索到"));
    }
}
