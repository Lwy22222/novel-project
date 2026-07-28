package com.example.novel_ai_service.model.DTO;

import java.util.List;

import lombok.Data;

@Data
public class BookMetaDTO {
    private String title;          // 书名
    private String author;         // 作者
    private Integer finishStatue;  // 完结状态
    private String description;    // 剧情摘要 + 人物关系
    private Boolean notFound = false; // 🌟 核心：是否未搜索到这本书的标志，默认是 false
    private List<String> tags; 
}
