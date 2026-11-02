package com.example.novel_ai_service.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

class BookDigestDTOTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("能按磕CP向 snake_case JSON 往返序列化")
    void jsonRoundTripUsesSnakeCaseKeys() throws Exception {
        BookDigestDTO source = sample();

        String json = objectMapper.writeValueAsString(source);

        assertTrue(json.contains("\"book_title\""));
        assertTrue(json.contains("\"genres_and_tags\""));
        assertTrue(json.contains("\"character_dynamics\""));
        assertTrue(json.contains("\"cp_pattern\""));
        assertTrue(json.contains("\"character_tropes\""));
        assertTrue(json.contains("\"trope_labels\""));
        assertTrue(json.contains("\"interaction_style\""));
        assertTrue(json.contains("\"core_conflict\""));
        assertTrue(json.contains("\"search_digest\""));

        BookDigestDTO restored = objectMapper.readValue(json, BookDigestDTO.class);
        assertEquals(source.getBookTitle(), restored.getBookTitle());
        assertEquals(source.getGenresAndTags(), restored.getGenresAndTags());
        assertEquals("矜贵猫猫", restored.getCharacterDynamics().getCharacterTropes().get(0));
        assertEquals("江停", restored.getCharacterProfiles().getProtagonists().get(0).getName());
        assertEquals(source.getPlotSummary().getEnding(), restored.getPlotSummary().getEnding());
        assertEquals(source.getSearchDigest(), restored.getSearchDigest());
    }

    @Test
    @DisplayName("也能兼容 camelCase 以及旧字段 tags 别名")
    void jsonAliasAcceptsCamelCaseAndLegacyTags() throws Exception {
        String json = """
                {
                  "bookTitle": "测试",
                  "tags": ["强强"],
                  "characterDynamics": {
                    "cpPattern": "猫受 x 狗攻",
                    "characterTropes": ["矜贵猫猫"],
                    "interactionStyle": "宠溺"
                  },
                  "characterProfiles": {
                    "protagonists": [
                      {
                        "name": "甲",
                        "roleType": "主受",
                        "personalityTraits": ["冷静"],
                        "tropeLabels": ["高岭之花"],
                        "summary": "简述"
                      }
                    ],
                    "supportingCharacters": "乙",
                    "antagonists": "丙"
                  },
                  "plotSummary": {
                    "coreConflict": "冲突",
                    "beginning": "开端",
                    "development": "发展",
                    "climax": "高潮",
                    "ending": "HE"
                  },
                  "searchDigest": "检索摘要"
                }
                """;

        BookDigestDTO dto = objectMapper.readValue(json, BookDigestDTO.class);

        assertEquals("测试", dto.getBookTitle());
        assertEquals(List.of("强强"), dto.getGenresAndTags());
        assertEquals("猫受 x 狗攻", dto.getCharacterDynamics().getCpPattern());
        assertEquals("甲", dto.getCharacterProfiles().getProtagonists().get(0).getName());
        assertEquals("HE", dto.getPlotSummary().getEnding());
        assertEquals("检索摘要", dto.getSearchDigest());
    }

    private BookDigestDTO sample() {
        BookDigestDTO dto = new BookDigestDTO();
        dto.setBookTitle("破云");
        dto.setGenresAndTags(List.of("刑侦", "强强", "耽美", "救赎"));

        BookDigestDTO.CharacterDynamics dynamics = new BookDigestDTO.CharacterDynamics();
        dynamics.setCpPattern("清冷病弱高智商受 x 桀骜忠犬警官攻");
        dynamics.setCharacterTropes(List.of("矜贵猫猫", "忠诚大狗", "病弱大佬", "护短攻"));
        dynamics.setInteractionStyle("攻极尽宠溺护短；受表面疏离，只在他面前卸力依赖。");
        dto.setCharacterDynamics(dynamics);

        BookDigestDTO.Protagonist first = new BookDigestDTO.Protagonist();
        first.setName("江停");
        first.setRoleType("主受");
        first.setPersonalityTraits(List.of("冷静", "疏离", "敏锐"));
        first.setTropeLabels(List.of("矜贵猫猫", "病弱大佬"));
        first.setSummary("前缉毒精英，把软肋只交给严峫。");

        BookDigestDTO.Protagonist second = new BookDigestDTO.Protagonist();
        second.setName("严峫");
        second.setRoleType("主攻");
        second.setPersonalityTraits(List.of("护短", "热烈", "忠诚"));
        second.setTropeLabels(List.of("忠诚大狗", "护短攻"));
        second.setSummary("建宁刑侦，把人护在身前。");

        BookDigestDTO.CharacterProfiles profiles = new BookDigestDTO.CharacterProfiles();
        profiles.setProtagonists(List.of(first, second));
        profiles.setSupportingCharacters("杨媚、马翔等");
        profiles.setAntagonists("闻劭/黑桃K");
        dto.setCharacterProfiles(profiles);

        BookDigestDTO.PlotSummary plot = new BookDigestDTO.PlotSummary();
        plot.setCoreConflict("旧案与身份秘密撕开两人之间的信任与守护");
        plot.setBeginning("江停苏醒后与严峫重逢");
        plot.setDevelopment("一边追查，一边把命和软肋交给对方");
        plot.setClimax("生死边缘把人从深渊里拽回来");
        plot.setEnding("江停离开警队，与严峫 HE");
        dto.setPlotSummary(plot);
        dto.setSearchDigest("清冷猫受江停 x 忠犬警官严峫，强强救赎，HE。");
        return dto;
    }
}
