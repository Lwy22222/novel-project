package com.example.novel_ai_service.Service.Impl;

import java.io.IOException;
import java.net.URL;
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

    @Value("${book.source-dir:./data/book}")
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
                if (isDigestUsable(digest)) {
                    return digest;
                }
                last = new IllegalStateException("结构化摘要缺少 search_digest 或 CP 人设字段");
            } catch (Exception e) {
                last = e;
                log.warn("【BookDigestService】解析全书 JSON 失败，第 {} 次: {}", attempt, e.getMessage());
            }
        }
        throw new RuntimeException("生成结构化摘要失败", last);
    }

    private static boolean isDigestUsable(BookDigestDTO digest) {
        if (digest == null || !StringUtils.hasText(digest.getSearchDigest())) {
            return false;
        }
        BookDigestDTO.CharacterDynamics dynamics = digest.getCharacterDynamics();
        return dynamics != null
                && StringUtils.hasText(dynamics.getCpPattern())
                && StringUtils.hasText(dynamics.getInteractionStyle());
    }

    private void normalizeDigest(BookDigestDTO digest, String fallbackTitle) {
        if (!StringUtils.hasText(digest.getBookTitle()) && StringUtils.hasText(fallbackTitle)) {
            digest.setBookTitle(fallbackTitle);
        }
        if (digest.getGenresAndTags() == null) {
            digest.setGenresAndTags(new ArrayList<>());
        }
        if (digest.getCharacterDynamics() == null) {
            digest.setCharacterDynamics(new BookDigestDTO.CharacterDynamics());
        }
        if (digest.getCharacterDynamics().getCharacterTropes() == null) {
            digest.getCharacterDynamics().setCharacterTropes(new ArrayList<>());
        }
        if (digest.getCharacterDynamics().getCpPattern() == null) {
            digest.getCharacterDynamics().setCpPattern("");
        }
        if (digest.getCharacterDynamics().getInteractionStyle() == null) {
            digest.getCharacterDynamics().setInteractionStyle("");
        }
        if (digest.getCharacterProfiles() == null) {
            digest.setCharacterProfiles(new BookDigestDTO.CharacterProfiles());
        }
        if (digest.getCharacterProfiles().getProtagonists() == null) {
            digest.getCharacterProfiles().setProtagonists(new ArrayList<>());
        }
        for (BookDigestDTO.Protagonist protagonist : digest.getCharacterProfiles().getProtagonists()) {
            if (protagonist.getPersonalityTraits() == null) {
                protagonist.setPersonalityTraits(new ArrayList<>());
            }
            if (protagonist.getTropeLabels() == null) {
                protagonist.setTropeLabels(new ArrayList<>());
            }
            if (protagonist.getName() == null) {
                protagonist.setName("");
            }
            if (protagonist.getRoleType() == null) {
                protagonist.setRoleType("");
            }
            if (protagonist.getSummary() == null) {
                protagonist.setSummary("");
            }
        }
        if (digest.getCharacterProfiles().getSupportingCharacters() == null) {
            digest.getCharacterProfiles().setSupportingCharacters("");
        }
        if (digest.getCharacterProfiles().getAntagonists() == null) {
            digest.getCharacterProfiles().setAntagonists("");
        }
        if (digest.getPlotSummary() == null) {
            digest.setPlotSummary(new BookDigestDTO.PlotSummary());
        }
        if (digest.getSearchDigest() == null) {
            digest.setSearchDigest("");
        }
    }

    private Path resolveBookFile(String fileName) {
        Path dir = resolveSourceDir();
        if (StringUtils.hasText(fileName)) {
            String requested = fileName.trim();
            if (requested.contains("..") || requested.contains("/") || requested.contains("\\")) {
                Path target = dir.resolve(requested).normalize();
                if (!isSafeChild(target, dir)) {
                    throw new IllegalArgumentException("非法文件路径");
                }
            }
            return findNamedTxt(dir, requested).orElseThrow(() -> new IllegalArgumentException(
                    "找不到小说文件: " + requested + "。源目录: " + dir.toAbsolutePath()
                            + "，现有文件: " + listTxtNames(dir)));
        }
        return firstTxt(dir).orElseThrow(() -> new IllegalArgumentException(
                "源目录中没有 txt 小说文件: " + dir.toAbsolutePath()
                        + "，现有文件: " + listTxtNames(dir)));
    }

    /**
     * 不依赖启动工作目录：从配置、user.dir、代码所在位置向上找带 txt 的 data/book。
     */
    private Path resolveSourceDir() {
        List<Path> tried = new ArrayList<>();
        for (Path candidate : sourceDirCandidates()) {
            addCandidate(tried, candidate);
            if (containsTxt(candidate)) {
                log.info("【BookDigestService】命中小说源目录: {}", candidate.toAbsolutePath());
                return candidate.toAbsolutePath().normalize();
            }
        }
        throw new IllegalArgumentException(
                "小说源目录不存在或里面没有 txt。book.source-dir=[" + sourceDir + "], user.dir=["
                        + System.getProperty("user.dir") + "], 已尝试: " + tried
                        + "。请把小说放到 novel-ai-service/data/book/");
    }

    private List<Path> sourceDirCandidates() {
        List<Path> candidates = new ArrayList<>();
        Path userDir = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        String configured = sourceDir == null ? "" : sourceDir.trim();
        if (StringUtils.hasText(configured)) {
            Path raw = Path.of(configured);
            addCandidate(candidates, raw.isAbsolute() ? raw : userDir.resolve(raw));
        }
        for (Path start : discoveryStarts(userDir)) {
            Path current = start;
            for (int i = 0; i < 8 && current != null; i++) {
                addCandidate(candidates, current.resolve("data/book"));
                addCandidate(candidates, current.resolve("novel-ai-service/data/book"));
                addCandidate(candidates, current.resolve("noval/novel-ai-service/data/book"));
                current = current.getParent();
            }
        }
        return candidates;
    }

    private List<Path> discoveryStarts(Path userDir) {
        List<Path> starts = new ArrayList<>();
        addCandidate(starts, userDir);
        Path codeLocation = codeSourcePath();
        if (codeLocation != null) {
            addCandidate(starts, Files.isDirectory(codeLocation) ? codeLocation : codeLocation.getParent());
        }
        return starts;
    }

    private Path codeSourcePath() {
        try {
            URL location = BookDigestServiceImpl.class.getProtectionDomain().getCodeSource().getLocation();
            if (location == null) {
                return null;
            }
            return Path.of(location.toURI());
        } catch (Exception e) {
            log.debug("无法从代码位置解析模块目录: {}", e.getMessage());
            return null;
        }
    }

    private Optional<Path> findNamedTxt(Path dir, String requested) {
        Path exact = dir.resolve(requested).normalize();
        if (isSafeChild(exact, dir) && Files.isRegularFile(exact)) {
            return Optional.of(exact);
        }
        String withExt = requested.toLowerCase().endsWith(".txt") ? requested : requested + ".txt";
        Path asTxt = dir.resolve(withExt).normalize();
        if (isSafeChild(asTxt, dir) && Files.isRegularFile(asTxt)) {
            return Optional.of(asTxt);
        }
        String needle = stripBookDecorations(requested);
        Path matched = null;
        int hits = 0;
        for (Path path : listTxtFiles(dir)) {
            String name = stripBookDecorations(path.getFileName().toString());
            if (name.contains(needle) || needle.contains(name)) {
                hits++;
                matched = path;
            }
        }
        if (hits == 1) {
            return Optional.of(matched);
        }
        return Optional.empty();
    }

    private Optional<Path> firstTxt(Path dir) {
        List<Path> files = listTxtFiles(dir);
        return files.isEmpty() ? Optional.empty() : Optional.of(files.get(0));
    }

    private List<Path> listTxtFiles(Path dir) {
        List<Path> files = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return files;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.txt")) {
            for (Path path : stream) {
                if (Files.isRegularFile(path)) {
                    files.add(path);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("扫描小说源目录失败: " + dir, e);
        }
        return files;
    }

    private String listTxtNames(Path dir) {
        List<String> names = new ArrayList<>();
        for (Path path : listTxtFiles(dir)) {
            names.add(path.getFileName().toString());
        }
        return names.isEmpty() ? "（无）" : names.toString();
    }

    private static boolean containsTxt(Path dir) {
        if (!Files.isDirectory(dir)) {
            return false;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.txt")) {
            return stream.iterator().hasNext();
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean isSafeChild(Path target, Path dir) {
        Path base = dir.toAbsolutePath().normalize();
        Path file = target.toAbsolutePath().normalize();
        return file.startsWith(base);
    }

    static String stripBookDecorations(String name) {
        if (name == null) {
            return "";
        }
        String stripped = name.replaceAll("(?i)\\.txt$", "");
        stripped = stripped.replace("《", "").replace("》", "");
        stripped = stripped.replaceAll("作者[:：].*$", "");
        return stripped.trim();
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
