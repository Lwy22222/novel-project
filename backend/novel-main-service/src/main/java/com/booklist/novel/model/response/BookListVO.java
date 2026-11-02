package com.booklist.novel.model.response;

import java.util.List;

public record BookListVO(
    Long bookid,
    String title,
    String author,
    String description,
    String coverUrl,
    List<String> tagList) {
} 
