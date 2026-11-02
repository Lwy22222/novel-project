package com.example.novel_ai_service.Service;

import com.booklist.common.dto.BookMetaDTO;

public interface IBookAiService {
    public BookMetaDTO autoFillBook(String bookName);
    public BookMetaDTO autoFillBook(String bookName, String authorName);
}
