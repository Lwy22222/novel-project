package com.example.novel_ai_service.Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

class KnowledgeSearchLiveTest {

    private static final String SEARCH_URL = "http://127.0.0.1:8081/api/v1/book-ai/knowledge/search";
    private static final long INDEXED_BOOK_ID = 202L;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("向量检索能查到刚入库的 bookId=202 测试小说")
    void searchFindsIndexedBook202() throws Exception {
        JsonNode hits = search("林深把外套披到苏晚肩上", 8, null);

        assertTrue(hits.isArray() && hits.size() > 0, "向量检索没有返回结果");
        boolean found = false;
        for (JsonNode hit : hits) {
            JsonNode payload = hit.path("payload");
            if (payload.path("book_id").asLong() == INDEXED_BOOK_ID) {
                found = true;
                long pointId = hit.path("id").asLong();
                assertTrue(pointId >= 202001L && pointId <= 202007L,
                        "命中点 ID 不属于 bookId=202: " + pointId);
                assertEquals("链路测试小说", payload.path("book_title").asText());
            }
        }
        assertTrue(found, "向量检索结果里没有 bookId=202 的数据: " + hits);
    }

    @Test
    @DisplayName("按 character 过滤后仍能查到 bookId=202 的人物点")
    void searchCharacterFindsIndexedBook202() throws Exception {
        JsonNode hits = search("林深", 8, "character");

        assertTrue(hits.isArray() && hits.size() > 0, "人物检索没有返回结果");
        boolean found = false;
        for (JsonNode hit : hits) {
            JsonNode payload = hit.path("payload");
            assertEquals("character", payload.path("type").asText());
            if (payload.path("book_id").asLong() == INDEXED_BOOK_ID) {
                found = true;
            }
        }
        assertTrue(found, "人物检索结果里没有 bookId=202 的数据: " + hits);
    }

    private JsonNode search(String query, int limit, String type) throws Exception {
        StringBuilder url = new StringBuilder(SEARCH_URL)
                .append("?q=").append(URLEncoder.encode(query, StandardCharsets.UTF_8))
                .append("&limit=").append(limit);
        if (type != null) {
            url.append("&type=").append(URLEncoder.encode(type, StandardCharsets.UTF_8));
        }
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url.toString()))
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, response.statusCode(), "检索接口调用失败: " + response.body());
        return objectMapper.readTree(response.body());
    }
}
