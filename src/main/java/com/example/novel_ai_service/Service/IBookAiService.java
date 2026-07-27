package com.example.novel_ai_service.Service;

import com.example.novel_ai_service.model.DTO.BookMetaDTO;

public interface IBookAiService {
    public BookMetaDTO autoFillBook(String bookName);
    public BookMetaDTO autoFillBook(String bookName, String authorName);
}
