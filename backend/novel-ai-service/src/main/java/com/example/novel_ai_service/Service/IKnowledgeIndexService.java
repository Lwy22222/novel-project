package com.example.novel_ai_service.Service;

import java.util.List;
import java.util.Map;

import com.example.novel_ai_service.vector.KnowledgeIndexResult;
import com.example.novel_ai_service.vector.KnowledgeSearchHit;

public interface IKnowledgeIndexService {

    KnowledgeIndexResult indexDigest(String fileName);

    List<KnowledgeSearchHit> search(String query, Integer limit, String type);

    List<Map<String, Object>> listIndexedPoints();
}
