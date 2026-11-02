package com.booklist.common.feign;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.booklist.common.dto.BookMetaDTO;
import com.booklist.common.dto.KnowledgeSearchHitDTO;

/**
 * 主服务调用 AI 服务的 Feign 契约，路径需与 novel-ai-service 控制器保持一致。
 */
@FeignClient(name = "novel-ai-service", url = "${ai.service.url:http://localhost:8081}")
public interface IAiBookClient {

    @GetMapping("/api/v1/book-ai/autofill")
    BookMetaDTO generateDraft(
            @RequestParam("bookName") String bookName,
            @RequestParam(value = "authorName", required = false) String authorName
    );

    @GetMapping("/api/v1/book-ai/knowledge/search")
    List<KnowledgeSearchHitDTO> searchKnowledge(
        @RequestParam("q") String query,
        @RequestParam(value = "limit", required = false) Integer limit,
        @RequestParam(value = "type", required = false) String type
);
}
