package com.booklist.common.dto;

import java.util.Map;

import lombok.Data;

@Data
public class KnowledgeSearchHitDTO {
    private long id;
    private float score;
    private Map<String, Object> payload;
}
