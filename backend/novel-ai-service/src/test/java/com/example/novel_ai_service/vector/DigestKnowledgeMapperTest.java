package com.example.novel_ai_service.vector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.example.novel_ai_service.dto.BookDigestDTO;
import com.example.novel_ai_service.dto.BookDigestDTO.Protagonist;

class DigestKnowledgeMapperTest {

    @Test
    @DisplayName("按 bookId 拆成 1 条概要、2 条人设、4 条剧情，ID 从 bookId*1000 起")
    void mapsDigestByBookId() {
        BookDigestDTO digest = samplePoyun();

        List<KnowledgePoint> points = DigestKnowledgeMapper.fromDigest(12L, digest);

        assertEquals(7, points.size());
        assertEquals(12001L, points.get(0).getId());
        assertEquals("book_summary", points.get(0).getPayload().get("type"));
        assertEquals(12L, points.get(0).getPayload().get("book_id"));
        assertEquals("破云", points.get(0).getPayload().get("book_title"));
        assertEquals(List.of("刑侦", "现代耽美"), points.get(0).getPayload().get("genres_and_tags"));
        assertEquals("清冷病弱高智商受江停 x 桀骜忠犬警官攻严峫", points.get(0).getPayload().get("search_digest"));
        assertEquals("清冷病弱高智商受江停 x 桀骜忠犬警官攻严峫", points.get(0).getEmbedText());

        KnowledgePoint jiangTing = points.get(1);
        assertEquals(12002L, jiangTing.getId());
        assertEquals("character", jiangTing.getPayload().get("type"));
        assertEquals(12L, jiangTing.getPayload().get("book_id"));
        assertEquals("江停", jiangTing.getPayload().get("character_name"));
        assertEquals("主受", jiangTing.getPayload().get("role_type"));
        assertEquals(List.of("矜贵猫猫", "病弱大佬"), jiangTing.getPayload().get("trope_labels"));
        assertTrue(jiangTing.getEmbedText().contains("江停"));
        assertTrue(jiangTing.getEmbedText().contains("前恭州缉毒警"));

        KnowledgePoint yan = points.get(2);
        assertEquals(12003L, yan.getId());
        assertEquals("严峫", yan.getPayload().get("character_name"));
        assertEquals("主攻", yan.getPayload().get("role_type"));

        KnowledgePoint climax = points.get(5);
        assertEquals(12006L, climax.getId());
        assertEquals("plot", climax.getPayload().get("type"));
        assertEquals(12L, climax.getPayload().get("book_id"));
        assertEquals("climax", climax.getPayload().get("plot_stage"));
        assertEquals("江停为救严峫暴露卧底身份，与黑桃K对峙，严峫拼死相救，两人坠崖。",
                climax.getPayload().get("content"));
        assertEquals("beginning", points.get(3).getPayload().get("plot_stage"));
        assertEquals("development", points.get(4).getPayload().get("plot_stage"));
        assertEquals("ending", points.get(6).getPayload().get("plot_stage"));
        assertEquals(12007L, points.get(6).getId());
    }

    @Test
    @DisplayName("空剧情阶段会被跳过")
    void skipsBlankPlotStages() {
        BookDigestDTO digest = new BookDigestDTO();
        digest.setBookTitle("测试书");
        digest.setSearchDigest("一句话概要");
        digest.getPlotSummary().setClimax("高潮");

        List<KnowledgePoint> points = DigestKnowledgeMapper.fromDigest(3L, digest);

        assertEquals(2, points.size());
        assertEquals(3001L, points.get(0).getId());
        assertEquals("book_summary", points.get(0).getPayload().get("type"));
        assertEquals(3002L, points.get(1).getId());
        assertEquals("climax", points.get(1).getPayload().get("plot_stage"));
        assertEquals(3L, points.get(0).getPayload().get("book_id"));
    }

    private BookDigestDTO samplePoyun() {
        BookDigestDTO digest = new BookDigestDTO();
        digest.setBookTitle("破云");
        digest.setGenresAndTags(List.of("刑侦", "现代耽美"));
        digest.setSearchDigest("清冷病弱高智商受江停 x 桀骜忠犬警官攻严峫");

        Protagonist shou = new Protagonist();
        shou.setName("江停");
        shou.setRoleType("主受");
        shou.setTropeLabels(List.of("矜贵猫猫", "病弱大佬"));
        shou.setSummary("前恭州缉毒警，因爆炸案昏迷三年，苏醒后暗中调查真相。");

        Protagonist gong = new Protagonist();
        gong.setName("严峫");
        gong.setRoleType("主攻");
        gong.setTropeLabels(List.of("忠诚大狗", "护短攻"));
        gong.setSummary("建宁市局刑侦副队长，家世显赫，性格张扬不羁。");

        digest.getCharacterProfiles().setProtagonists(List.of(shou, gong));
        digest.getPlotSummary().setBeginning("江停苏醒后卷入KTV冻尸案。");
        digest.getPlotSummary().setDevelopment("两人合作破案，感情逐渐升温。");
        digest.getPlotSummary().setClimax("江停为救严峫暴露卧底身份，与黑桃K对峙，严峫拼死相救，两人坠崖。");
        digest.getPlotSummary().setEnding("江停击毙黑桃K，与严峫终成眷属。");
        return digest;
    }
}
