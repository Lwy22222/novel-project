package com.example.novel_ai_service.Controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.novel_ai_service.Service.IKnowledgeIndexService;
import com.example.novel_ai_service.vector.KnowledgeIndexResult;
import com.example.novel_ai_service.vector.KnowledgeSearchHit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/book-ai/knowledge")
@RequiredArgsConstructor
@Slf4j
public class KnowledgeController {

    private final IKnowledgeIndexService knowledgeIndexService;

    /**
     * 把 book.digest.output-dir 下对应的摘要 JSON 写入 Qdrant。
     * fileName 传书名或文件名，例如 破云、破云.json。
     */
    @PostMapping("/index")
    public KnowledgeIndexResult index(@RequestParam("fileName") String fileName) {
        log.info("【KnowledgeController】收到向量入库请求 -> 文件: [{}]", fileName);
        KnowledgeIndexResult result = knowledgeIndexService.indexDigest(fileName);
        log.info("【KnowledgeController】入库成功: 《{}》 {} 条", result.getBookTitle(), result.getPointCount());
        return result;
    }

    /**
     * 用同一套 BGE 模型检索小说知识库。
     */
    @GetMapping("/search")
    public List<KnowledgeSearchHit> search(
            @RequestParam("q") String query,
            @RequestParam(value = "limit", required = false) Integer limit,
            @RequestParam(value = "type", required = false) String type) {
        log.info("【KnowledgeController】知识库检索 -> q=[{}], type=[{}]", query, type);
        return knowledgeIndexService.search(query, limit, type);
    }

    @GetMapping("/points")
    public List<Map<String, Object>> points() {
        return knowledgeIndexService.listIndexedPoints();
    }
}
