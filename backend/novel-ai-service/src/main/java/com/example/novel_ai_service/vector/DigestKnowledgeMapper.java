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

    /**
     * 按 MySQL 书籍 ID 拆分摘要。点 ID 从 bookId * 1000 往后排，payload 都带同一个 book_id。
     */
    public static List<KnowledgePoint> fromDigest(Long bookId, BookDigestDTO digest) {
        if (bookId == null || bookId <= 0) {
            throw new IllegalArgumentException("bookId 不能为空");
        }
        if (digest == null) {
            throw new IllegalArgumentException("摘要不能为空");
        }
        String title = digest.getBookTitle() == null ? "" : digest.getBookTitle().trim();
        if (!StringUtils.hasText(title)) {
            throw new IllegalArgumentException("摘要缺少 book_title");
        }

        List<KnowledgePoint> points = new ArrayList<>();
        long nextId = bookId * 1000L;

        String searchDigest = nullToEmpty(digest.getSearchDigest());
        nextId++;
        points.add(KnowledgePoint.builder()
                .id(nextId)
                .embedText(searchDigest)
                .payload(summaryPayload(bookId, title, digest.getGenresAndTags(), searchDigest))
                .build());

        if (digest.getCharacterProfiles() != null && digest.getCharacterProfiles().getProtagonists() != null) {
            for (Protagonist protagonist : digest.getCharacterProfiles().getProtagonists()) {
                if (protagonist == null || !StringUtils.hasText(protagonist.getName())) {
                    continue;
                }
                nextId++;
                points.add(characterPoint(nextId, bookId, title, protagonist));
            }
        }

        if (digest.getPlotSummary() != null) {
            for (String stage : PLOT_STAGES) {
                String content = plotContent(digest, stage);
                if (!StringUtils.hasText(content)) {
                    continue;
                }
                nextId++;
                points.add(plotPoint(nextId, bookId, title, stage, content));
            }
        }
        return points;
    }

    private static KnowledgePoint characterPoint(long id, Long bookId, String title, Protagonist protagonist) {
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
        payload.put("book_id", bookId);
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

    private static KnowledgePoint plotPoint(long id, Long bookId, String title, String stage, String content) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "plot");
        payload.put("book_id", bookId);
        payload.put("book_title", title);
        payload.put("plot_stage", stage);
        payload.put("content", content);
        return KnowledgePoint.builder()
                .id(id)
                .embedText(content)
                .payload(payload)
                .build();
    }

    private static Map<String, Object> summaryPayload(Long bookId, String title, List<String> tags, String searchDigest) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "book_summary");
        payload.put("book_id", bookId);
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
