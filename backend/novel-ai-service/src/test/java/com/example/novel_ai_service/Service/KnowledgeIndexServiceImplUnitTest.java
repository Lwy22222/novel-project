package com.example.novel_ai_service.Service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.example.novel_ai_service.Service.Impl.KnowledgeIndexServiceImpl;
import com.example.novel_ai_service.dto.BookDigestDTO;
import com.example.novel_ai_service.dto.BookDigestDTO.Protagonist;
import com.example.novel_ai_service.vector.KnowledgeIndexResult;
import com.example.novel_ai_service.vector.QdrantVectorStore;

class KnowledgeIndexServiceImplUnitTest {

    @Test
    @DisplayName("indexDigest(bookId, digest) 拆点后写入 Qdrant，payload 带 book_id")
    void indexDigestByBookIdWritesPointsWithBookId() {
        FakeEmbeddingService embeddingService = new FakeEmbeddingService();
        FakeQdrantVectorStore qdrantVectorStore = new FakeQdrantVectorStore();
        KnowledgeIndexServiceImpl service = new KnowledgeIndexServiceImpl(embeddingService, qdrantVectorStore);

        KnowledgeIndexResult result = service.indexDigest(12L, sampleDigest());

        assertEquals(12L, result.getBookId());
        assertEquals("破云", result.getBookTitle());
        assertEquals(7, result.getPointCount());
        assertEquals(List.of(12001L, 12002L, 12003L, 12004L, 12005L, 12006L, 12007L), result.getIds());
        assertEquals(7, qdrantVectorStore.lastPoints.size());
        assertEquals(12001L, qdrantVectorStore.lastPoints.get(0).get("id"));
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = (Map<String, Object>) qdrantVectorStore.lastPoints.get(0).get("payload");
        assertEquals(12L, payload.get("book_id"));
    }

    @Test
    @DisplayName("bookId 为空时拒绝入库")
    void rejectsMissingBookId() {
        KnowledgeIndexServiceImpl service = new KnowledgeIndexServiceImpl(
                new FakeEmbeddingService(), new FakeQdrantVectorStore());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.indexDigest(null, sampleDigest()));

        assertEquals("bookId 不能为空", exception.getMessage());
    }

    private BookDigestDTO sampleDigest() {
        BookDigestDTO digest = new BookDigestDTO();
        digest.setBookTitle("破云");
        digest.setSearchDigest("清冷病弱高智商受江停 x 桀骜忠犬警官攻严峫");

        Protagonist shou = new Protagonist();
        shou.setName("江停");
        Protagonist gong = new Protagonist();
        gong.setName("严峫");
        digest.getCharacterProfiles().setProtagonists(List.of(shou, gong));
        digest.getPlotSummary().setBeginning("开端");
        digest.getPlotSummary().setDevelopment("发展");
        digest.getPlotSummary().setClimax("高潮");
        digest.getPlotSummary().setEnding("结局");
        return digest;
    }

    private static final class FakeEmbeddingService implements IEmbeddingService {
        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public int vectorSize() {
            return 512;
        }

        @Override
        public List<float[]> embed(List<String> texts) {
            List<float[]> vectors = new ArrayList<>(texts.size());
            for (int i = 0; i < texts.size(); i++) {
                vectors.add(new float[] {0.1f});
            }
            return vectors;
        }
    }

    private static final class FakeQdrantVectorStore extends QdrantVectorStore {
        private List<Map<String, Object>> lastPoints = List.of();

        @Override
        public void ensureCollection(int vectorSize) {
        }

        @Override
        public void upsert(List<Map<String, Object>> points) {
            this.lastPoints = points;
        }

        @Override
        public String collectionName() {
            return "novel_knowledge_base";
        }
    }
}
