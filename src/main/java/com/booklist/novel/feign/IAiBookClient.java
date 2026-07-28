package com.booklist.novel.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.booklist.novel.model.request.BookMetaDTO;

// @FeignClient(name = "/api/v1/book-ai", url = "http://localhost:8081")
// public interface IAiClient { // 建议改名叫 IAiClient，避免和本地 Service 搞混

//     // 这里只有方法声明，绝对不要写实现类！ Spring 会在后台自动实现它！
//     @PostMapping("/ai/book/generate-draft")
//     BookMetaDTO generateDraft(@RequestParam("bookName") String bookName,@RequestParam("author") String author);
// }

// name 随意，url 指向 8081
@FeignClient(name = "novel-ai-service", url = "http://localhost:8081")
public interface IAiBookClient {

    // 1. 改为 @GetMapping
    // 2. 路径写完整路径：/api/v1/book-ai/autofill
    @GetMapping("/api/v1/book-ai/autofill")
    BookMetaDTO generateDraft(
            @RequestParam("bookName") String bookName,
            @RequestParam(value = "authorName", required = false) String authorName // 必须叫 authorName！
    );
}