package com.example.novel_ai_service.dto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * 小说结构化摘要，字段名与落盘 JSON（snake_case）对齐。
 */
@Data
public class BookDigestDTO {

    @JsonProperty("book_title")
    @JsonAlias("bookTitle")
    private String bookTitle = "";

    private List<String> tags = new ArrayList<>();

    @JsonProperty("character_profiles")
    @JsonAlias("characterProfiles")
    private Map<String, String> characterProfiles = new LinkedHashMap<>();

    @JsonProperty("plot_summary")
    @JsonAlias("plotSummary")
    private PlotSummary plotSummary = new PlotSummary();

    @JsonProperty("ending_summary")
    @JsonAlias("endingSummary")
    private String endingSummary = "";

    @JsonProperty("search_digest")
    @JsonAlias("searchDigest")
    private String searchDigest = "";

    @Data
    public static class PlotSummary {
        private String beginning = "";
        private String development = "";
        private String climax = "";
    }
}
