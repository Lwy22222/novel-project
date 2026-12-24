package com.booklist.common.feign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

class IAiBookClientContractTest {

    @Test
    @DisplayName("Feign 指向 novel-ai-service，默认地址为 8081")
    void feignClientPointsToAiService() {
        FeignClient feignClient = IAiBookClient.class.getAnnotation(FeignClient.class);

        assertEquals("novel-ai-service", feignClient.name());
        assertEquals("${ai.service.url:http://localhost:8081}", feignClient.url());
    }

    @Test
    @DisplayName("Feign 路径和参数名必须与 AI 控制器 /api/v1/book-ai/autofill 对齐")
    void generateDraftMappingMatchesAiController() throws Exception {
        Method method = IAiBookClient.class.getMethod("generateDraft", String.class, String.class);
        GetMapping mapping = method.getAnnotation(GetMapping.class);
        RequestParam bookName = (RequestParam) method.getParameters()[0].getAnnotation(RequestParam.class);
        RequestParam authorName = (RequestParam) method.getParameters()[1].getAnnotation(RequestParam.class);

        assertEquals("/api/v1/book-ai/autofill", mapping.value()[0]);
        assertEquals("bookName", bookName.value());
        assertEquals("authorName", authorName.value());
        assertTrue(bookName.required());
        assertFalse(authorName.required());
    }

    @Test
    @DisplayName("Feign 上传路径和参数名必须与 AI 控制器 /api/v1/book-ai/digest/index 对齐")
    void generateFileMappingMatchesAiController() throws Exception {
        Method method = IAiBookClient.class.getMethod("generateFile", Long.class, MultipartFile.class);
        PostMapping mapping = method.getAnnotation(PostMapping.class);
        RequestParam bookId = (RequestParam) method.getParameters()[0].getAnnotation(RequestParam.class);
        RequestPart file = (RequestPart) method.getParameters()[1].getAnnotation(RequestPart.class);

        assertEquals("/api/v1/book-ai/digest/index", mapping.value()[0]);
        assertEquals(MediaType.MULTIPART_FORM_DATA_VALUE, mapping.consumes()[0]);
        assertEquals("bookId", bookId.value());
        assertEquals("file", file.value());
    }
}
