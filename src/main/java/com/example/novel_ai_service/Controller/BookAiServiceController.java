package com.example.novel_ai_service.Controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.novel_ai_service.Service.IBookAiService;
import com.example.novel_ai_service.model.DTO.BookMetaDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/book-ai")
@RequiredArgsConstructor
@Slf4j
public class BookAiServiceController {
    
    private final IBookAiService bookAiService;

    
    /**
     * 自动补全/检索图书元数据 (GET 方式，适合简单查询)
     *
     * @param bookName   书名 (必填)
     * @param authorName 作者名 (选填，用于消除同名书歧义)
     * @return BookMetaDTO
     */
    @GetMapping("/autofill")
    public BookMetaDTO autoFillBookGet(
            @RequestParam("bookName") String bookName,
            @RequestParam(value = "authorName", required = false) String authorName) {
        

        if (bookName == null || bookName.trim().isEmpty()) {
            log.warn("【BookAiController】请求阻断: 书名不能为空！");
            throw new IllegalArgumentException("书名不能为空");
        }

        // 2. 正常业务执行与异常日志打印
        try {
            log.info("【BookAiController】收到图书补全请求 -> 书名: [{}], 作者: [{}]", bookName, authorName);
            
            BookMetaDTO result = bookAiService.autoFillBook(bookName.trim(), authorName);
            
            log.info("【BookAiController】图书《{}》补全成功！", bookName);
            return result;

        } catch (RuntimeException e) {
            log.warn("【BookAiController】自动补全图书被阻断，原因: {}", e.getMessage());
            throw e; // 继续向上抛出，后续重构时统一捕捉
        } catch (Exception e) {
            log.error("【BookAiController】补全图书《{}》发生系统异常", bookName, e);
            throw new RuntimeException("服务器开小差了，请稍后再试", e);
        }
    }
}
