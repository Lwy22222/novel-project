package com.example.novel_ai_service.Controller;

import java.util.Optional;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.novel_ai_service.Service.IBookDigestService;
import com.example.novel_ai_service.dto.BookDigestDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/book-ai")
@RequiredArgsConstructor
@Slf4j
public class BookDigestController {

    private final IBookDigestService bookDigestService;

    /**
     * 读取本地 data/book 中的 txt，按章切分并生成结构化摘要 JSON。
     * fileName 可省略，或只传书名（如 破云），不必写全《破云》作者：淮上.txt。
     *
     * @param fileName    文件名，缺省时处理目录中第一个 txt
     * @param maxChapters 仅处理前 N 章，便于试跑；缺省则处理全书
     */
    @PostMapping("/digest")
    public BookDigestDTO generateDigest(
            @RequestParam(value = "fileName", required = false) String fileName,
            @RequestParam(value = "maxChapters", required = false) Integer maxChapters) {
        try {
            log.info("【BookDigestController】收到摘要请求 -> 文件: [{}], maxChapters: [{}]", fileName, maxChapters);
            BookDigestDTO result = bookDigestService.generateDigest(fileName, maxChapters);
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
