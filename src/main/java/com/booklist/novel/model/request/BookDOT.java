package com.booklist.novel.model.request;

public record BookDOT(    
    String title,
    String author,
    String coverUrl,
    String description,
    Integer status,
    Integer finishStatue) {
    
} 
