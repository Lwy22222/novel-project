package com.example.novel_ai_service.vector;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.util.StringUtils;

import com.example.novel_ai_service.dto.BookDigestDTO;
import com.example.novel_ai_service.dto.BookDigestDTO.Protagonist;

/**
 * 把结构化摘要拆成 book_summary / character / plot 三类向量点。
 */
public final class DigestKnowledgeMapper {

    private static final String[] PLOT_STAGES = {"beginning", "development", "climax", "ending"};

    private DigestKnowledgeMapper() {
    }

    public static List<KnowledgePoint> fromDigest(BookDigestDTO digest) {
        if (digest == null) {
            throw new IllegalArgumentException("摘要不能为空");
        }
        String title = digest.getBookTitle() == null ? "" : digest.getBookTitle().trim();
        if (!StringUtils.hasText(title)) {
            throw new IllegalArgumentException("摘要缺少 book_title");
        }

        List<KnowledgePoint> points = new ArrayList<>();
        // get the BaseIdID
        long nextId = bookBaseId(title);

        String searchDigest = nullToEmpty(digest.getSearchDigest());
        nextId++;
        points.add(KnowledgePoint.builder()
                .id(nextId)
                .embedText(searchDigest)
                .payload(summaryPayload(title, digest.getGenresAndTags(), searchDigest))
                .build());

        if (digest.getCharacterProfiles() != null && digest.getCharacterProfiles().getProtagonists() != null) {
            for (Protagonist protagonist : digest.getCharacterProfiles().getProtagonists()) {
                if (protagonist == null || !StringUtils.hasText(protagonist.getName())) {
                    continue;
                }
                nextId++;
                points.add(characterPoint(nextId, title, protagonist));
            }
        }

        if (digest.getPlotSummary() != null) {
            for (String stage : PLOT_STAGES) {
                String content = plotContent(digest, stage);
                if (!StringUtils.hasText(content)) {
                    continue;
                }
                nextId++;
                points.add(plotPoint(nextId, title, stage, content));
            }
        }
        return points;
    }

    // 多项式滚动哈希算法（Polynomial Rolling Hash） 和 数值映射逻辑（也称哈希映射或哈希散列）
    static long bookBaseId(String bookTitle) {
        if ("破云".equals(bookTitle)) {
            return 1000L;
        }
        long value = 0;
        for (int i = 0; i < bookTitle.length(); i++) {
            value = (value * 31 + bookTitle.charAt(i)) & 0xffffffffL;
        }
        return ((value % 8000) + 2) * 1000L;
    }

    private static KnowledgePoint characterPoint(long id, String title, Protagonist protagonist) {
        String name = protagonist.getName().trim();
        String roleType = nullToEmpty(protagonist.getRoleType());
        List<String> tropes = protagonist.getTropeLabels() == null ? List.of() : protagonist.getTropeLabels();
        String summary = nullToEmpty(protagonist.getSummary());

        List<String> embedParts = new ArrayList<>();
        embedParts.add(name);
        if (StringUtils.hasText(roleType)) {
            embedParts.add(roleType);
        }
        if (!tropes.isEmpty()) {
            embedParts.add(String.join("、", tropes));
        }
        if (StringUtils.hasText(summary)) {
            embedParts.add(summary);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "character");
        payload.put("book_title", title);
        payload.put("character_name", name);
        payload.put("role_type", roleType);
        payload.put("trope_labels", tropes);
        payload.put("summary", summary);

        return KnowledgePoint.builder()
                .id(id)
                .embedText(String.join("。", embedParts))
                .payload(payload)
                .build();
    }

    private static KnowledgePoint plotPoint(long id, String title, String stage, String content) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "plot");
        payload.put("book_title", title);
        payload.put("plot_stage", stage);
        payload.put("content", content);
        return KnowledgePoint.builder()
                .id(id)
                .embedText(content)
                .payload(payload)
                .build();
    }

    private static Map<String, Object> summaryPayload(String title, List<String> tags, String searchDigest) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "book_summary");
        payload.put("book_title", title);
        payload.put("genres_and_tags", tags == null ? List.of() : tags);
        payload.put("search_digest", searchDigest);
        return payload;
    }

    private static String plotContent(BookDigestDTO digest, String stage) {
        BookDigestDTO.PlotSummary plot = digest.getPlotSummary();
        switch (stage) {
            case "beginning":
                return nullToEmpty(plot.getBeginning());
            case "development":
                return nullToEmpty(plot.getDevelopment());
            case "climax":
                return nullToEmpty(plot.getClimax());
            case "ending":
                return nullToEmpty(plot.getEnding());
            default:
                return "";
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
