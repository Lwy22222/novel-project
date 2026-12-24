package com.example.novel_ai_service.Controller;

import java.util.List;
import java.util.Optional;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.novel_ai_service.Service.IBookDigestService;
import com.example.novel_ai_service.Service.IKnowledgeIndexService;
import com.example.novel_ai_service.dto.BookDigestDTO;
import com.example.novel_ai_service.vector.KnowledgeIndexResult;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/book-ai")
@RequiredArgsConstructor
@Slf4j
public class BookDigestController {

    private final IBookDigestService bookDigestService;
    private final IKnowledgeIndexService knowledgeIndexService;

    /**
     * 接收上传的 txt，先按章生成摘要列表，再汇总为结构化 JSON。
     *
     * @param file        上传的小说文本
     * @param maxChapters 仅处理前 N 章，便于试跑；缺省则处理全书
     */
    @PostMapping(value = "/digest", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BookDigestDTO generateDigest(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "maxChapters", required = false) Integer maxChapters) {
        try {
            log.info("【BookDigestController】收到摘要请求 -> 文件: [{}], maxChapters: [{}]",
                    file == null ? null : file.getOriginalFilename(), maxChapters);
            List<String> chapterSummaries = bookDigestService.generateDigest(file, maxChapters);
            BookDigestDTO result = bookDigestService.buildBookDigest(chapterSummaries);
            log.info("【BookDigestController】摘要生成成功: 《{}》", result.getBookTitle());
            return result;
        } catch (IllegalArgumentException e) {
            log.warn("【BookDigestController】请求被阻断: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("【BookDigestController】生成摘要失败", e);
            throw new RuntimeException("生成小说摘要失败，请稍后再试", e);
        }
    }

    /**
     * 上传 bookId 和 TXT：按章摘要 → 全书结构化摘要 → 按 bookId 写入 Qdrant。
     */
    @PostMapping(value = "/digest/index", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public KnowledgeIndexResult analyzeAndIndex(
            @RequestParam("bookId") Long bookId,
            @RequestParam("file") MultipartFile file) {
        if (bookId == null || bookId <= 0) {
            throw new IllegalArgumentException("bookId 不能为空");
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        log.info("【BookDigestController】收到分析入库请求 -> bookId={}, file={}",
                bookId, file.getOriginalFilename());
        List<String> chapterSummaries = bookDigestService.generateDigest(file, null);
        BookDigestDTO digest = bookDigestService.buildBookDigest(chapterSummaries);
        KnowledgeIndexResult result = knowledgeIndexService.indexDigest(bookId, digest);
        log.info("【BookDigestController】分析入库完成: bookId={} 《{}》 {} 条",
                result.getBookId(), result.getBookTitle(), result.getPointCount());
        return result;
    }

    /**
     * 读取已经落盘的结构化摘要。
     */
    @GetMapping("/digest")
    public BookDigestDTO getDigest(@RequestParam("fileName") String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("文件名不能为空");
        }
        Optional<BookDigestDTO> stored = bookDigestService.loadStoredDigest(fileName.trim());
        return stored.orElseThrow(() -> new IllegalArgumentException("尚未生成该书摘要，请先调用 POST /api/v1/book-ai/digest"));
    }
}
