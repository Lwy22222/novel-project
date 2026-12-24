package com.example.novel_ai_service.vector;

import java.util.List;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class KnowledgeIndexResult {

    private String collection;
    private Long bookId;
    private String bookTitle;
    private int pointCount;
    private List<Long> ids;
}
