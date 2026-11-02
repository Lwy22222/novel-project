package com.booklist.novel.model.request;

import java.util.List;

public record BookDOT(    
    String title,
    String author,
    String coverUrl,
    String description,
    Integer status,
    Integer finishStatue,
    List<String> tags) {
    
} 
