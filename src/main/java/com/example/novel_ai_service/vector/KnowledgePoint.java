package com.example.novel_ai_service.vector;

import java.util.Map;

import lombok.Builder;
import lombok.Data;

/**
 * 一条待写入 Qdrant 的知识切片：用 embedText 算向量，payload 供过滤和展示。
 */
@Data
@Builder
public class KnowledgePoint {

    private long id;
    private String embedText;
    private Map<String, Object> payload;
}
