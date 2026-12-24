package com.example.novel_ai_service.Service;

import java.util.List;
import java.util.Optional;

import org.springframework.web.multipart.MultipartFile;

import com.booklist.common.dto.BookMetaDTO;
import com.example.novel_ai_service.dto.BookDigestDTO;

public interface IBookDigestService {

    /**
     * 读取上传的 TXT，按章切分并逐章摘要。
     *
     * @param file        上传的小说文本
     * @param maxChapters 仅处理前 N 章；为空则处理全书
     * @return 按原文顺序排列的章节摘要
     */
    List<String> generateDigest(MultipartFile file, Integer maxChapters);

    /**
     * 把章节摘要交给大模型，生成全书结构化摘要。
     */
    BookDigestDTO buildBookDigest(List<String> chapterSummaries);

    /**
     * 把第0章元数据和全书摘要转成主服务需要的 BookMetaDTO。
     */
    BookMetaDTO toBookMeta(List<String> chapterSummaries, BookDigestDTO digest);

    Optional<BookDigestDTO> loadStoredDigest(String fileName);
}
