package com.example.novel_ai_service.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

class BookDigestDTOTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("能按约定的 snake_case JSON 往返序列化")
    void jsonRoundTripUsesSnakeCaseKeys() throws Exception {
        BookDigestDTO source = sample();

        String json = objectMapper.writeValueAsString(source);

        assertTrue(json.contains("\"book_title\""));
        assertTrue(json.contains("\"character_profiles\""));
        assertTrue(json.contains("\"plot_summary\""));
        assertTrue(json.contains("\"ending_summary\""));
        assertTrue(json.contains("\"search_digest\""));
        assertTrue(json.contains("\"反派/对立阵营\""));

        BookDigestDTO restored = objectMapper.readValue(json, BookDigestDTO.class);
        assertEquals(source.getBookTitle(), restored.getBookTitle());
        assertEquals(source.getTags(), restored.getTags());
        assertEquals(source.getCharacterProfiles().get("主角"), restored.getCharacterProfiles().get("主角"));
        assertEquals(source.getPlotSummary().getBeginning(), restored.getPlotSummary().getBeginning());
        assertEquals(source.getSearchDigest(), restored.getSearchDigest());
    }

    @Test
    @DisplayName("也能兼容 camelCase 别名，防止模型偶尔不按 schema 输出")
    void jsonAliasAcceptsCamelCase() throws Exception {
        String json = """
                {
                  "bookTitle": "测试",
                  "tags": ["标签"],
                  "characterProfiles": { "主角": "甲" },
                  "plotSummary": { "beginning": "开端", "development": "发展", "climax": "高潮" },
                  "endingSummary": "HE",
                  "searchDigest": "检索摘要"
                }
                """;

        BookDigestDTO dto = objectMapper.readValue(json, BookDigestDTO.class);

        assertEquals("测试", dto.getBookTitle());
        assertEquals("HE", dto.getEndingSummary());
        assertEquals("检索摘要", dto.getSearchDigest());
        assertEquals("开端", dto.getPlotSummary().getBeginning());
    }

    private BookDigestDTO sample() {
        BookDigestDTO dto = new BookDigestDTO();
        dto.setBookTitle("破云");
        dto.setTags(List.of("刑侦", "强强", "悬疑"));
        Map<String, String> profiles = new LinkedHashMap<>();
        profiles.put("主角", "江停，冷静克制的前刑警");
        profiles.put("主要配角", "严峫，建宁市局刑侦");
        profiles.put("反派/对立阵营", "闻劭/黑桃K");
        dto.setCharacterProfiles(profiles);
        BookDigestDTO.PlotSummary plot = new BookDigestDTO.PlotSummary();
        plot.setBeginning("江停苏醒");
        plot.setDevelopment("追查旧案");
        plot.setClimax("对决黑桃K");
        dto.setPlotSummary(plot);
        dto.setEndingSummary("江停离开警队任教，与严峫 HE");
        dto.setSearchDigest("x".repeat(320));
        return dto;
    }
}
