package com.example.novel_ai_service.Service;

import java.util.List;
import java.util.Map;

import com.example.novel_ai_service.dto.BookDigestDTO;
import com.example.novel_ai_service.vector.KnowledgeIndexResult;
import com.example.novel_ai_service.vector.KnowledgeSearchHit;

public interface IKnowledgeIndexService {

    KnowledgeIndexResult indexDigest(String fileName);

    /**
     * 把一份结构化摘要拆成多条向量点写入 Qdrant。
     * 后续按 bookId 删除、修改也走这一层。
     */
    KnowledgeIndexResult indexDigest(Long bookId, BookDigestDTO digest);

    List<KnowledgeSearchHit> search(String query, Integer limit, String type);

    List<Map<String, Object>> listIndexedPoints();
}
