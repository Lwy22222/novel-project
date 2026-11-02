package com.booklist.novel.service;

import java.util.List;

import com.booklist.common.dto.BookMetaDTO;
import com.booklist.novel.model.response.BookListVO;

public interface IBookAiService {

    // 1. 获取 AI 草稿
    public BookMetaDTO getAiDraft(String bookName,String author);
    

    public List<BookListVO> getKnowledgeBooks(String descripion);
}
