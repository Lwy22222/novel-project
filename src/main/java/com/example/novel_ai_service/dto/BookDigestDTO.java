package com.example.novel_ai_service.dto;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

/**
 * 面向磕 CP / 恋爱向检索的小说结构化摘要。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BookDigestDTO {

    @JsonProperty("book_title")
    @JsonAlias("bookTitle")
    private String bookTitle = "";

    @JsonProperty("genres_and_tags")
    @JsonAlias({"genresAndTags", "tags"})
    private List<String> genresAndTags = new ArrayList<>();

    @JsonProperty("character_dynamics")
    @JsonAlias("characterDynamics")
    private CharacterDynamics characterDynamics = new CharacterDynamics();

    @JsonProperty("character_profiles")
    @JsonAlias("characterProfiles")
    private CharacterProfiles characterProfiles = new CharacterProfiles();

    @JsonProperty("plot_summary")
    @JsonAlias("plotSummary")
    private PlotSummary plotSummary = new PlotSummary();

    @JsonProperty("search_digest")
    @JsonAlias("searchDigest")
    private String searchDigest = "";

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CharacterDynamics {
        @JsonProperty("cp_pattern")
        @JsonAlias("cpPattern")
        private String cpPattern = "";

        @JsonProperty("character_tropes")
        @JsonAlias("characterTropes")
        private List<String> characterTropes = new ArrayList<>();

        @JsonProperty("interaction_style")
        @JsonAlias("interactionStyle")
        private String interactionStyle = "";
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CharacterProfiles {
        private List<Protagonist> protagonists = new ArrayList<>();

        @JsonProperty("supporting_characters")
        @JsonAlias("supportingCharacters")
        private String supportingCharacters = "";

        private String antagonists = "";
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Protagonist {
        private String name = "";

        @JsonProperty("role_type")
        @JsonAlias("roleType")
        private String roleType = "";

        @JsonProperty("personality_traits")
        @JsonAlias("personalityTraits")
        private List<String> personalityTraits = new ArrayList<>();

        @JsonProperty("trope_labels")
        @JsonAlias("tropeLabels")
        private List<String> tropeLabels = new ArrayList<>();

        private String summary = "";
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PlotSummary {
        @JsonProperty("core_conflict")
        @JsonAlias("coreConflict")
        private String coreConflict = "";

        private String beginning = "";
        private String development = "";
        private String climax = "";
        private String ending = "";
    }
}
