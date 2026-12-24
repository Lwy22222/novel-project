package com.example.novel_ai_service.vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import lombok.extern.slf4j.Slf4j;

/**
 * Qdrant REST 客户端，负责 collection 创建、点写入和检索。
 */
@Component
@Slf4j
public class QdrantVectorStore {

    private static final String[] PAYLOAD_INDEXES = {
            "type", "book_title", "character_name", "plot_stage"
    };
    private static final String BOOK_ID_INDEX = "book_id";

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${qdrant.base-url:http://127.0.0.1:6333}")
    private String baseUrl = "http://127.0.0.1:6333";

    @Value("${qdrant.collection:novel_knowledge_base}")
    private String collection = "novel_knowledge_base";

    public String collectionName() {
        return collection;
    }

    public void ensureCollection(int vectorSize) {
        Map<String, Object> existing = getCollectionOrNull();
        if (existing != null) {
            Integer size = readVectorSize(existing);
            if (size != null && size == vectorSize) {
                log.info("【Qdrant】collection {} 已存在，维度={}", collection, size);
                ensurePayloadIndexes();
                return;
            }
            log.warn("【Qdrant】collection {} 维度不匹配（{} vs {}），将重建", collection, size, vectorSize);
            exchange(HttpMethod.DELETE, collectionUrl(""), null, Map.class);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        Map<String, Object> vectors = new LinkedHashMap<>();
        vectors.put("size", vectorSize);
        vectors.put("distance", "Cosine");
        body.put("vectors", vectors);
        exchange(HttpMethod.PUT, collectionUrl(""), body, Map.class);
        log.info("【Qdrant】已创建 collection {}，维度={}", collection, vectorSize);
        ensurePayloadIndexes();
    }

    public void upsert(List<Map<String, Object>> points) {
        if (points == null || points.isEmpty()) {
            return;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("points", points);
        exchange(HttpMethod.PUT, collectionUrl("/points?wait=true"), body, Map.class);
        log.info("【Qdrant】已写入 {} 个向量点到 {}", points.size(), collection);
    }

    @SuppressWarnings("unchecked")
    public List<KnowledgeSearchHit> search(float[] vector, int limit, String typeFilter) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("vector", toList(vector));
        body.put("limit", limit <= 0 ? 5 : limit);
        body.put("with_payload", true);
        if (typeFilter != null && !typeFilter.isBlank()) {
            Map<String, Object> match = Map.of("key", "type", "match", Map.of("value", typeFilter));
            body.put("filter", Map.of("must", List.of(match)));
        }
        Map<String, Object> response = exchange(
                HttpMethod.POST, collectionUrl("/points/search"), body, Map.class);
        Object result = response == null ? null : response.get("result");
        if (!(result instanceof List<?> hits)) {
            return List.of();
        }
        List<KnowledgeSearchHit> parsed = new ArrayList<>();
        for (Object hitObj : hits) {
            if (!(hitObj instanceof Map<?, ?> hit)) {
                continue;
            }
            parsed.add(KnowledgeSearchHit.builder()
                    .id(asLong(hit.get("id")))
                    .score(asFloat(hit.get("score")))
                    .payload(hit.get("payload") instanceof Map<?, ?> payload
                            ? (Map<String, Object>) payload
                            : Map.of())
                    .build());
        }
        return parsed;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> scrollAll(int limit) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("limit", limit <= 0 ? 64 : limit);
        body.put("with_payload", true);
        body.put("with_vector", false);
        Map<String, Object> response = exchange(
                HttpMethod.POST, collectionUrl("/points/scroll"), body, Map.class);
        Object result = response == null ? null : response.get("result");
        if (!(result instanceof Map<?, ?> resultMap)) {
            return List.of();
        }
        Object points = resultMap.get("points");
        if (!(points instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> parsed = new ArrayList<>();
        for (Object point : list) {
            if (point instanceof Map<?, ?> map) {
                parsed.add((Map<String, Object>) map);
            }
        }
        return parsed;
    }

    private void ensurePayloadIndexes() {
        for (String field : PAYLOAD_INDEXES) {
            createPayloadIndex(field, "keyword");
        }
        createPayloadIndex(BOOK_ID_INDEX, "integer");
    }

    private void createPayloadIndex(String field, String schema) {
        try {
            exchange(HttpMethod.PUT, collectionUrl("/index"),
                    Map.of("field_name", field, "field_schema", schema), Map.class);
        } catch (RuntimeException e) {
            log.debug("【Qdrant】payload 索引 {} 可能已存在: {}", field, e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getCollectionOrNull() {
        try {
            return exchange(HttpMethod.GET, collectionUrl(""), null, Map.class);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 404) {
                return null;
            }
            throw e;
        }
    }

    @SuppressWarnings("unchecked")
    private Integer readVectorSize(Map<String, Object> collectionInfo) {
        try {
            Map<String, Object> result = (Map<String, Object>) collectionInfo.get("result");
            Map<String, Object> config = (Map<String, Object>) result.get("config");
            Map<String, Object> params = (Map<String, Object>) config.get("params");
            Object vectors = params.get("vectors");
            if (vectors instanceof Map<?, ?> vectorMap) {
                Object size = vectorMap.get("size");
                if (size instanceof Number number) {
                    return number.intValue();
                }
            }
        } catch (Exception e) {
            log.warn("【Qdrant】无法读取 collection 维度: {}", e.getMessage());
        }
        return null;
    }

    private String collectionUrl(String suffix) {
        String root = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return root + "/collections/" + collection + suffix;
    }

    private <T> T exchange(HttpMethod method, String url, Object body, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        if (body != null) {
            headers.setContentType(MediaType.APPLICATION_JSON);
        }
        HttpEntity<Object> entity = new HttpEntity<>(body, headers);
        ResponseEntity<T> response = restTemplate.exchange(url, method, entity, type);
        return response.getBody();
    }

    private static List<Float> toList(float[] vector) {
        List<Float> values = new ArrayList<>(vector.length);
        for (float value : vector) {
            values.add(value);
        }
        return values;
    }

    private static long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0L;
        }
        return Long.parseLong(value.toString());
    }

    private static float asFloat(Object value) {
        if (value instanceof Number number) {
            return number.floatValue();
        }
        return 0f;
    }
}
