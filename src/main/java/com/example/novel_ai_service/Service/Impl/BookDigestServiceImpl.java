package com.example.novel_ai_service.Service.Impl;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;

import com.example.novel_ai_service.Service.IBookDigestService;
import com.example.novel_ai_service.Service.ILLMService;
import com.example.novel_ai_service.dto.BookDigestDTO;
import com.example.novel_ai_service.model.ChapterText;
import com.example.novel_ai_service.splitter.BookTextReader;
import com.example.novel_ai_service.splitter.ChapterSplitter;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class BookDigestServiceImpl implements IBookDigestService {

    private static final String LLM_UNAVAILABLE = "AI 模块暂时无法响应";
    private static final int LLM_RETRY = 3;

    private final ILLMService llmService;

    @Value("${book.source-dir:src/main/resources/book}")
    private String sourceDir;

    @Value("${book.digest.output-dir:./data/digests}")
    private String outputDir;

    @Value("${book.digest.max-chapter-chars:12000}")
    private int maxChapterChars = 12000;

    @Value("${book.digest.max-concat-chars:24000}")
    private int maxConcatChars = 24000;

    @Value("${book.digest.request-interval-ms:0}")
    private long requestIntervalMs = 0;

    @Value("${book.digest.resume-enabled:true}")
    private boolean resumeEnabled = true;

    @Value("classpath:prompts/chapter_summary.md")
    private Resource chapterPromptResource;

    @Value("classpath:prompts/book_digest.md")
    private Resource digestPromptResource;

    private String chapterSystemPrompt;
    private String chapterUserPromptTemplate;
    private String digestSystemPrompt;
    private String digestUserPromptTemplate;
    private String mergePromptTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .enable(SerializationFeature.INDENT_OUTPUT);

    @PostConstruct
    public void init() {
        this.chapterSystemPrompt = "";
        this.chapterUserPromptTemplate = "";
        parsePromptFile(chapterPromptResource, (title, body) -> {
            if (title.startsWith("SYSTEM_PROMPT")) {
                this.chapterSystemPrompt = body;
            } else if (title.startsWith("USER_PROMPT")) {
                this.chapterUserPromptTemplate = body;
            }
        });
        parsePromptFile(digestPromptResource, (title, body) -> {
            if (title.startsWith("SYSTEM_PROMPT")) {
                this.digestSystemPrompt = body;
            } else if (title.startsWith("USER_PROMPT")) {
                this.digestUserPromptTemplate = body;
            } else if (title.startsWith("MERGE_PROMPT")) {
                this.mergePromptTemplate = body;
            }
        });
        if (!StringUtils.hasText(chapterSystemPrompt) || !StringUtils.hasText(chapterUserPromptTemplate)
                || !StringUtils.hasText(digestSystemPrompt) || !StringUtils.hasText(digestUserPromptTemplate)
                || !StringUtils.hasText(mergePromptTemplate)) {
            throw new IllegalStateException("小说摘要 Prompt 模板解析不完整");
        }
        log.info("【BookDigestService】摘要 Prompt 模板解析成功，book.source-dir={}, user.dir={}",
                sourceDir, System.getProperty("user.dir"));
    }

    @Override
    public BookDigestDTO generateDigest(String fileName, Integer maxChapters) {
        Path bookFile = resolveBookFile(fileName);
        String actualFileName = bookFile.getFileName().toString();
        log.info("【BookDigestService】开始处理小说文件: {}", bookFile.toAbsolutePath());

        String rawText = readBookText(bookFile);
        String bookTitle = ChapterSplitter.extractBookTitle(actualFileName, rawText);
        List<ChapterText> chapters = ChapterSplitter.split(rawText);
        if (chapters.isEmpty()) {
            throw new IllegalArgumentException("未能从文件中切分出任何章节: " + actualFileName);
        }
        if (maxChapters != null && maxChapters > 0 && maxChapters < chapters.size()) {
            chapters = new ArrayList<>(chapters.subList(0, maxChapters));
            log.info("【BookDigestService】仅处理前 {} 章", maxChapters);
        }

        Path outputRoot = resolveDir(outputDir, true);
        List<String> chapterSummaries = summarizeChapters(bookTitle, actualFileName, chapters, outputRoot);
        String joined = mergeIfNeeded(bookTitle, chapterSummaries);
        BookDigestDTO digest = generateStructuredDigest(bookTitle, joined);
        normalizeDigest(digest, bookTitle);

        Path digestFile = digestFileOf(outputRoot, actualFileName);
        writeJson(digestFile, digest);
        log.info("【BookDigestService】结构化摘要已写入: {}", digestFile.toAbsolutePath());
        return digest;
    }

    @Override
    public Optional<BookDigestDTO> loadStoredDigest(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            throw new IllegalArgumentException("文件名不能为空");
        }
        Path digestFile = digestFileOf(resolveDir(outputDir, false), fileName.trim());
        if (!Files.isRegularFile(digestFile)) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(digestFile.toFile(), BookDigestDTO.class));
        } catch (IOException e) {
            throw new RuntimeException("读取已存储摘要失败: " + digestFile, e);
        }
    }

    private List<String> summarizeChapters(String bookTitle, String fileName, List<ChapterText> chapters, Path outputRoot) {
        Map<Integer, ChapterSummaryRecord> byIndex = new LinkedHashMap<>();
        if (resumeEnabled) {
            ChapterCheckpoint checkpoint = loadCheckpoint(outputRoot, fileName);
            if (checkpoint != null && checkpoint.getChapters() != null) {
                for (ChapterSummaryRecord record : checkpoint.getChapters()) {
                    byIndex.put(record.getIndex(), record);
                }
            }
        }

        for (ChapterText chapter : chapters) {
            ChapterSummaryRecord record = byIndex.get(chapter.getIndex());
            if (record != null && StringUtils.hasText(record.getSummary())) {
                log.info("【BookDigestService】跳过已摘要章节 {}/{}: {}", chapter.getIndex(), chapters.size(), chapter.getTitle());
                continue;
            }
            String summary = summarizeOneChapter(bookTitle, chapter, chapters.size());
            record = new ChapterSummaryRecord();
            record.setIndex(chapter.getIndex());
            record.setTitle(chapter.getTitle());
            record.setSummary(summary);
            byIndex.put(chapter.getIndex(), record);
            saveCheckpoint(outputRoot, fileName, bookTitle, new ArrayList<>(byIndex.values()));
        }

        List<String> summaries = new ArrayList<>();
        for (ChapterText chapter : chapters) {
            ChapterSummaryRecord record = byIndex.get(chapter.getIndex());
            summaries.add(record == null ? "" : record.getSummary());
        }
        return summaries;
    }

    private String summarizeOneChapter(String bookTitle, ChapterText chapter, int total) {
        String content = truncateChapter(chapter.getContent());
        if (!StringUtils.hasText(content)) {
            return "第" + chapter.getIndex() + "章无可用正文。";
        }
        String userPrompt = chapterUserPromptTemplate
                .replace("{bookTitle}", nullToEmpty(bookTitle))
                .replace("{chapterTitle}", nullToEmpty(chapter.getTitle()))
                .replace("{chapterContent}", content);
        try {
            log.info("【BookDigestService】正在摘要第 {}/{} 章: {}", chapter.getIndex(), total, chapter.getTitle());
            String summary = callLlm(chapterSystemPrompt, userPrompt, false);
            return StringUtils.hasText(summary) ? summary.trim() : "第" + chapter.getIndex() + "章摘要为空。";
        } catch (Exception e) {
            log.warn("【BookDigestService】第 {} 章摘要失败，写入占位: {}", chapter.getIndex(), e.getMessage());
            return "第" + chapter.getIndex() + "章摘要生成失败。";
        }
    }

    private String mergeIfNeeded(String bookTitle, List<String> summaries) {
        List<String> current = new ArrayList<>(summaries);
        int round = 0;
        while (joinSummaries(current).length() > maxConcatChars && current.size() > 1) {
            round++;
            log.info("【BookDigestService】章节摘要过长，进行第 {} 轮压缩，当前 {} 段", round, current.size());
            List<String> merged = new ArrayList<>();
            int batchSize = Math.max(2, Math.min(10, current.size()));
            for (int i = 0; i < current.size(); i += batchSize) {
                List<String> batch = current.subList(i, Math.min(i + batchSize, current.size()));
                merged.add(mergeBatch(bookTitle, batch, i / batchSize + 1));
            }
            current = merged;
        }
        return joinSummaries(current);
    }

    private String mergeBatch(String bookTitle, List<String> batch, int batchNo) {
        String joined = joinSummaries(batch);
        String userPrompt = mergePromptTemplate.replace("{joinedSummaries}", joined);
        try {
            String merged = callLlm(chapterSystemPrompt, userPrompt, false);
            if (StringUtils.hasText(merged)) {
                return merged.trim();
            }
        } catch (Exception e) {
            log.warn("【BookDigestService】第 {} 批摘要压缩失败，回退为直接拼接: {}", batchNo, e.getMessage());
        }
        return joined;
    }

    private BookDigestDTO generateStructuredDigest(String bookTitle, String joinedSummaries) {
        String userPrompt = digestUserPromptTemplate
                .replace("{bookTitle}", nullToEmpty(bookTitle))
                .replace("{joinedSummaries}", joinedSummaries);
        Exception last = null;
        for (int attempt = 1; attempt <= LLM_RETRY; attempt++) {
            try {
                String json = extractJson(callLlm(digestSystemPrompt, userPrompt, true));
                BookDigestDTO digest = objectMapper.readValue(json, BookDigestDTO.class);
                if (digest != null && StringUtils.hasText(digest.getSearchDigest())) {
                    return digest;
                }
                last = new IllegalStateException("结构化摘要缺少 search_digest");
            } catch (Exception e) {
                last = e;
                log.warn("【BookDigestService】解析全书 JSON 失败，第 {} 次: {}", attempt, e.getMessage());
            }
        }
        throw new RuntimeException("生成结构化摘要失败", last);
    }

    private void normalizeDigest(BookDigestDTO digest, String fallbackTitle) {
        if (!StringUtils.hasText(digest.getBookTitle()) && StringUtils.hasText(fallbackTitle)) {
            digest.setBookTitle(fallbackTitle);
        }
        if (digest.getTags() == null) {
            digest.setTags(new ArrayList<>());
        }
        if (digest.getCharacterProfiles() == null) {
            digest.setCharacterProfiles(new LinkedHashMap<>());
        }
        digest.getCharacterProfiles().putIfAbsent("主角", "");
        digest.getCharacterProfiles().putIfAbsent("主要配角", "");
        digest.getCharacterProfiles().putIfAbsent("反派/对立阵营", "");
        if (digest.getPlotSummary() == null) {
            digest.setPlotSummary(new BookDigestDTO.PlotSummary());
        }
        if (digest.getEndingSummary() == null) {
            digest.setEndingSummary("");
        }
        if (digest.getSearchDigest() == null) {
            digest.setSearchDigest("");
        }
    }

    private Path resolveBookFile(String fileName) {
        Path dir = resolveSourceDir();
        if (StringUtils.hasText(fileName)) {
            Path target = dir.resolve(fileName.trim()).normalize();
            if (!target.startsWith(dir.normalize())) {
                throw new IllegalArgumentException("非法文件路径");
            }
            if (!Files.isRegularFile(target)) {
                throw new IllegalArgumentException("找不到小说文件: " + fileName);
            }
            return target;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.txt")) {
            for (Path path : stream) {
                if (Files.isRegularFile(path)) {
                    return path;
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("扫描小说源目录失败: " + dir, e);
        }
        throw new IllegalArgumentException("源目录中没有 txt 小说文件: " + dir.toAbsolutePath());
    }

    /**
     * 相对路径是相对 JVM 工作目录（user.dir）解析的，不是相对 application.properties。
     * 启动目录不同时，配置值很容易指到一个不存在的位置，因此会再尝试常见模块路径和 classpath:book。
     */
    private Path resolveSourceDir() {
        List<Path> tried = new ArrayList<>();
        for (Path candidate : sourceDirCandidates()) {
            if (!tried.contains(candidate)) {
                tried.add(candidate);
            }
            if (Files.isDirectory(candidate)) {
                log.info("【BookDigestService】命中小说源目录: {}", candidate);
                return candidate;
            }
        }
        throw new IllegalArgumentException(
                "小说源目录不存在。book.source-dir=[" + sourceDir + "], user.dir=["
                        + System.getProperty("user.dir") + "], 已尝试: " + tried
                        + "。相对路径会跟启动目录走，Windows 绝对路径请用正斜杠，例如 D:/Users/.../book");
    }

    private List<Path> sourceDirCandidates() {
        List<Path> candidates = new ArrayList<>();
        Path userDir = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        String configured = sourceDir == null ? "" : sourceDir.trim();
        if (StringUtils.hasText(configured)) {
            Path raw = Path.of(configured);
            addCandidate(candidates, raw.isAbsolute() ? raw : userDir.resolve(raw));
        }
        addCandidate(candidates, userDir.resolve("src/main/resources/book"));
        addCandidate(candidates, userDir.resolve("novel-ai-service/src/main/resources/book"));
        addCandidate(candidates, userDir.resolve("novel-main-service/src/main/resources/book"));
        addCandidate(candidates, userDir.resolve("noval/novel-ai-service/src/main/resources/book"));
        addCandidate(candidates, userDir.resolve("noval/novel-main-service/src/main/resources/book"));
        addCandidate(candidates, userDir.resolve("../novel-ai-service/src/main/resources/book"));
        addCandidate(candidates, userDir.resolve("../novel-main-service/src/main/resources/book"));
        addCandidate(candidates, userDir.resolve("../noval/novel-ai-service/src/main/resources/book"));
        addCandidate(candidates, userDir.resolve("../noval/novel-main-service/src/main/resources/book"));
        try {
            Resource classpathBook = new ClassPathResource("book");
            if (classpathBook.exists()) {
                addCandidate(candidates, classpathBook.getFile().toPath());
            }
        } catch (IOException ignored) {
            // 打成 jar 后 classpath 目录无法转成 File，忽略即可
        }
        return candidates;
    }

    private static void addCandidate(List<Path> candidates, Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        if (!candidates.contains(normalized)) {
            candidates.add(normalized);
        }
    }

    private Path resolveDir(String configured, boolean create) {
        Path dir = Path.of(configured == null ? "" : configured);
        if (!dir.isAbsolute()) {
            dir = Path.of(System.getProperty("user.dir")).resolve(dir);
        }
        dir = dir.normalize();
        if (create) {
            try {
                Files.createDirectories(dir);
            } catch (IOException e) {
                throw new RuntimeException("无法创建摘要输出目录: " + dir, e);
            }
        }
        return dir;
    }

    private String readBookText(Path bookFile) {
        try {
            return BookTextReader.read(bookFile);
        } catch (IOException e) {
            throw new RuntimeException("读取小说文件失败: " + bookFile, e);
        }
    }

    private String truncateChapter(String content) {
        if (content == null) {
            return "";
        }
        if (content.length() <= maxChapterChars) {
            return content;
        }
        int head = (int) (maxChapterChars * 0.6);
        int tail = maxChapterChars - head;
        return content.substring(0, head)
                + "\n……（中间正文已截断）……\n"
                + content.substring(content.length() - tail);
    }

    private String callLlm(String systemPrompt, String userPrompt, boolean requireJson) {
        RuntimeException last = new RuntimeException(LLM_UNAVAILABLE);
        for (int i = 1; i <= LLM_RETRY; i++) {
            sleepIfNeeded();
            String result = llmService.generate(systemPrompt, userPrompt, requireJson);
            if (StringUtils.hasText(result) && !result.contains(LLM_UNAVAILABLE)) {
                return result;
            }
            last = new RuntimeException(result == null ? LLM_UNAVAILABLE : result);
            log.warn("【BookDigestService】大模型调用失败，重试 {}/{}", i, LLM_RETRY);
        }
        throw last;
    }

    private void sleepIfNeeded() {
        if (requestIntervalMs <= 0) {
            return;
        }
        try {
            Thread.sleep(requestIntervalMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("摘要任务被中断", e);
        }
    }

    private ChapterCheckpoint loadCheckpoint(Path outputRoot, String fileName) {
        Path file = checkpointFileOf(outputRoot, fileName);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            return objectMapper.readValue(file.toFile(), ChapterCheckpoint.class);
        } catch (IOException e) {
            log.warn("【BookDigestService】章节检查点损坏，将重新摘要: {}", file);
            return null;
        }
    }

    private void saveCheckpoint(Path outputRoot, String fileName, String bookTitle, List<ChapterSummaryRecord> records) {
        ChapterCheckpoint checkpoint = new ChapterCheckpoint();
        checkpoint.setFileName(fileName);
        checkpoint.setBookTitle(bookTitle);
        checkpoint.setChapters(records);
        writeJson(checkpointFileOf(outputRoot, fileName), checkpoint);
    }

    private Path digestFileOf(Path outputRoot, String fileName) {
        return outputRoot.resolve(safeBaseName(fileName) + ".json");
    }

    private Path checkpointFileOf(Path outputRoot, String fileName) {
        return outputRoot.resolve(safeBaseName(fileName) + ".chapters.json");
    }

    private void writeJson(Path file, Object value) {
        try {
            Files.createDirectories(file.getParent());
            objectMapper.writeValue(file.toFile(), value);
        } catch (IOException e) {
            throw new RuntimeException("写入 JSON 失败: " + file, e);
        }
    }

    static String extractJson(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.trim();
        if (text.startsWith("```")) {
            text = text.replaceFirst("^```(?:json)?\\s*", "");
            int fence = text.lastIndexOf("```");
            if (fence >= 0) {
                text = text.substring(0, fence);
            }
            text = text.trim();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }

    static String safeBaseName(String fileName) {
        String base = ChapterSplitter.extractBookTitle(fileName, "");
        if (!StringUtils.hasText(base)) {
            base = "book";
        }
        return base.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
    }

    private static String joinSummaries(List<String> summaries) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < summaries.size(); i++) {
            builder.append("【第").append(i + 1).append("段】\n")
                    .append(summaries.get(i))
                    .append("\n\n");
        }
        return builder.toString().trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private void parsePromptFile(Resource resource, PromptSectionConsumer consumer) {
        try {
            String fullContent = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
            String[] sections = fullContent.split("## ");
            for (String section : sections) {
                if (!StringUtils.hasText(section)) {
                    continue;
                }
                int newline = section.indexOf('\n');
                if (newline < 0) {
                    continue;
                }
                String title = section.substring(0, newline).trim();
                String body = section.substring(newline + 1).trim();
                consumer.accept(title, body);
            }
        } catch (IOException e) {
            throw new RuntimeException("Prompt 资源文件读取失败: " + resource, e);
        }
    }

    @FunctionalInterface
    private interface PromptSectionConsumer {
        void accept(String title, String body);
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ChapterCheckpoint {
        private String fileName;
        private String bookTitle;
        private List<ChapterSummaryRecord> chapters;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ChapterSummaryRecord {
        private int index;
        private String title;
        private String summary;
    }
}
