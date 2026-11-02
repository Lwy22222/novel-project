package com.example.novel_ai_service.Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.novel_ai_service.Service.IKnowledgeIndexService;
import com.example.novel_ai_service.vector.KnowledgeIndexResult;
import com.example.novel_ai_service.vector.KnowledgeSearchHit;

@ExtendWith(MockitoExtension.class)
class KnowledgeControllerTest {

    @Mock
    private IKnowledgeIndexService knowledgeIndexService;

    @InjectMocks
    private KnowledgeController controller;

    @Test
    @DisplayName("POST /knowledge/index 把文件名交给入库服务")
    void indexDelegatesToService() {
        KnowledgeIndexResult result = KnowledgeIndexResult.builder()
                .collection("novel_knowledge_base")
                .bookTitle("破云")
                .pointCount(7)
                .ids(List.of(1001L, 1002L))
                .build();
        when(knowledgeIndexService.indexDigest("破云")).thenReturn(result);

        assertSame(result, controller.index("破云"));
        verify(knowledgeIndexService).indexDigest("破云");
    }

    @Test
    @DisplayName("GET /knowledge/search 把查询词和类型过滤交给检索服务")
    void searchDelegatesToService() {
        KnowledgeSearchHit hit = KnowledgeSearchHit.builder()
                .id(1002L)
                .score(0.88f)
                .payload(Map.of("character_name", "江停"))
                .build();
        when(knowledgeIndexService.search("病弱大佬", 3, "character")).thenReturn(List.of(hit));

        List<KnowledgeSearchHit> result = controller.search("病弱大佬", 3, "character");

        assertEquals(1, result.size());
        assertEquals(1002L, result.get(0).getId());
        verify(knowledgeIndexService).search("病弱大佬", 3, "character");
    }
}
