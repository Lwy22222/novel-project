package com.example.novel_ai_service.Service;

import java.util.Optional;

import com.example.novel_ai_service.dto.BookDigestDTO;

public interface IBookDigestService {

    /**
     * 读取 TXT、按章切分、逐章摘要、汇总为结构化 JSON 并落盘。
     *
     * @param fileName    源目录下的文件名；为空时取目录中第一个 txt
     * @param maxChapters 仅处理前 N 章；为空则处理全书
     */
    BookDigestDTO generateDigest(String fileName, Integer maxChapters);

    Optional<BookDigestDTO> loadStoredDigest(String fileName);
}
