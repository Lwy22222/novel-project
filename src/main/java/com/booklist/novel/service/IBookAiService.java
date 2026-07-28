package com.booklist.novel.service;

import com.booklist.novel.model.request.BookMetaDTO;

public interface IBookAiService {

    // 1. 获取 AI 草稿
    public BookMetaDTO getAiDraft(String bookName,String author);
    
}
