package com.example.novel_ai_service.vector;

import java.util.Map;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class KnowledgeSearchHit {

    private long id;
    private float score;
    private Map<String, Object> payload;
}
