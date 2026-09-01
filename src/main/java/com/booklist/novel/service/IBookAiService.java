package com.booklist.novel.service;

import com.booklist.common.dto.BookMetaDTO;

public interface IBookAiService {

    // 1. 获取 AI 草稿
    public BookMetaDTO getAiDraft(String bookName,String author);
    
}
