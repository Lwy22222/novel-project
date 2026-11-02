package com.booklist.common.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

class BookMetaDTOTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("新建 DTO 时 notFound 默认为 false，便于 Feign 正常反序列化")
    void defaultNotFoundIsFalse() {
        BookMetaDTO dto = new BookMetaDTO();
        assertNotNull(dto.getNotFound());
        assertFalse(dto.getNotFound());
    }

    @Test
    @DisplayName("JSON 往返后字段保持一致，主服务和 AI 服务才能共用同一传输格式")
    void jsonRoundTripKeepsFields() throws Exception {
        BookMetaDTO source = new BookMetaDTO();
        source.setTitle("诡秘之主");
        source.setAuthor("爱潜水的乌贼");
        source.setFinishStatue(1);
        source.setDescription("【剧情摘要】\n克苏鲁蒸汽朋克\n\n【人物关系】\n克莱恩与塔罗会");
        source.setNotFound(false);
        source.setTags(List.of("克苏鲁", "蒸汽朋克", "穿越"));

        String json = objectMapper.writeValueAsString(source);
        BookMetaDTO restored = objectMapper.readValue(json, BookMetaDTO.class);

        assertEquals(source.getTitle(), restored.getTitle());
        assertEquals(source.getAuthor(), restored.getAuthor());
        assertEquals(source.getFinishStatue(), restored.getFinishStatue());
        assertEquals(source.getDescription(), restored.getDescription());
        assertEquals(source.getNotFound(), restored.getNotFound());
        assertEquals(source.getTags(), restored.getTags());
    }

    @Test
    @DisplayName("能解析 AI 服务约定的未找到 JSON")
    void parseNotFoundPayload() throws Exception {
        String json = """
                {
                  "notFound": true,
                  "title": null,
                  "author": null,
                  "finishStatue": null,
                  "description": null,
                  "tags": []
                }
                """;

        BookMetaDTO dto = objectMapper.readValue(json, BookMetaDTO.class);

        assertEquals(Boolean.TRUE, dto.getNotFound());
        assertEquals(List.of(), dto.getTags());
    }
}
