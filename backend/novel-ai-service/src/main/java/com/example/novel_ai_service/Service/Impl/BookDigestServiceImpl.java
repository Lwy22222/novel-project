package com.example.novel_ai_service.Service.Impl;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.booklist.common.dto.BookMetaDTO;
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
    private static final Pattern CHAPTER_PATTERN =
            Pattern.compile("^第[0-9一二三四五六七八九十百千万]+[章节回卷集部篇].*");

    // 专门用来发网络请求的线程池
    private static final ExecutorService AI_EXECUTOR = Executors.newFixedThreadPool(5);
    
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
    public List<String> generateDigest(MultipartFile file, Integer maxChapters) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }

        String[] chapter0SystemPrompt = {""};
        String[] chapter0UserPromptTemplate = {""};
        parsePromptFile(new ClassPathResource("prompts/chapter0_meta.md"), (title, body) -> {
            if (title.startsWith("SYSTEM_PROMPT")) {
                chapter0SystemPrompt[0] = body;
            } else if (title.startsWith("USER_PROMPT")) {
                chapter0UserPromptTemplate[0] = body;
            }
        });
        if (!StringUtils.hasText(chapter0SystemPrompt[0]) || !StringUtils.hasText(chapter0UserPromptTemplate[0])) {
            throw new IllegalStateException("第0章 Prompt 模板解析不完整");
        }

        // 1. 信号量（刹车）：最多允许 5 个片段同时在内存里等 DeepSeek 回复
        Semaphore semaphore = new Semaphore(5);
        // 2. 按顺序存放每一段摘要的“取餐凭证”
        List<CompletableFuture<String>> futures = new ArrayList<>();

        StringBuilder chapter0Buffer = new StringBuilder();
        StringBuilder openingSample = new StringBuilder();
        StringBuilder buffer = new StringBuilder(22000);
        boolean seenFirstChapter = false;
        boolean chapter0Submitted = false;
        int submittedChapters = 0;
        boolean reachedLimit = false;
        String fileName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            String line;
            while ((line = reader.readLine()) != null) {
                if (openingSample.length() < 2000) {
                    openingSample.append(line).append("\n");
                }
                if (CHAPTER_PATTERN.matcher(line.trim()).matches()) {
                    if (!seenFirstChapter) {
                        seenFirstChapter = true;
                        submitChapter0Task(fileName, chapter0Buffer.toString(), openingSample.toString(),
                                chapter0SystemPrompt[0], chapter0UserPromptTemplate[0], semaphore, futures);
                        chapter0Submitted = true;
                        buffer.setLength(0);
                    } else if (buffer.length() > 0) {
                        submitSegmentTask(buffer.toString(), semaphore, futures);
                        submittedChapters++;
                        buffer.setLength(0);
                        if (maxChapters != null && maxChapters > 0 && submittedChapters >= maxChapters) {
                            reachedLimit = true;
                            break;
                        }
                    } else {
                        buffer.setLength(0);
                    }
                }
                if (seenFirstChapter) {
                    buffer.append(line).append("\n");
                } else {
                    chapter0Buffer.append(line).append("\n");
                }
            }
            if (!chapter0Submitted) {
                submitChapter0Task(fileName, chapter0Buffer.toString(), openingSample.toString(),
                        chapter0SystemPrompt[0], chapter0UserPromptTemplate[0], semaphore, futures);
            }
            // 处理文件末尾最后一段
            if (!reachedLimit && buffer.length() > 0) {
                submitSegmentTask(buffer.toString(), semaphore, futures);
            } else if (!seenFirstChapter && chapter0Buffer.length() > 0) {
                submitSegmentTask(chapter0Buffer.toString(), semaphore, futures);
            }
        } catch (IOException e) {
            throw new RuntimeException("读取上传小说失败", e);
        }

        if (futures.isEmpty()) {
            throw new IllegalArgumentException("未能从文件中切分出任何章节");
        }

        // 3. 按原始顺序兑换所有“取餐凭证”（join 会等待对应那一段算完）
        List<String> orderedSummaries = new ArrayList<>(futures.size());
        for (CompletableFuture<String> future : futures) {
            orderedSummaries.add(future.join());
        }
        return orderedSummaries;
    }

    private void submitChapter0Task(String fileName, String chapter0Text, String openingSample,
            String systemPrompt, String userPromptTemplate, Semaphore semaphore,
            List<CompletableFuture<String>> futures) {
        try {
            semaphore.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("摘要任务被中断", e);
        }

        String content = StringUtils.hasText(chapter0Text) ? chapter0Text : openingSample;
        if (content != null && content.length() > maxChapterChars) {
            content = content.substring(0, maxChapterChars);
        }
        String chapter0Content = StringUtils.hasText(content) ? content : "（第0章无正文，仅能参考文件名）";
        String userPrompt = userPromptTemplate
                .replace("{fileName}", fileName == null ? "" : fileName)
                .replace("{chapter0Content}", chapter0Content);

        CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
            try {
                String json = llmService.generate(systemPrompt, userPrompt, true);
                return StringUtils.hasText(json) ? json.trim() : "{\"book_title\":\"未知\",\"author\":\"未知\",\"description\":\"未知\"}";
            } catch (Exception e) {
                log.warn("【BookDigestService】第0章元数据提取失败: {}", e.getMessage());
                return "{\"book_title\":\"未知\",\"author\":\"未知\",\"description\":\"未知\"}";
            } finally {
                semaphore.release();
            }
        }, AI_EXECUTOR);
        futures.add(future);
    }

    @Override
    public BookDigestDTO buildBookDigest(List<String> chapterSummaries) {
        if (chapterSummaries == null || chapterSummaries.isEmpty()) {
            throw new IllegalArgumentException("章节摘要不能为空");
        }

        String joinedSummaries = joinSummaries(chapterSummaries);
        String userPrompt = digestUserPromptTemplate
                .replace("{bookTitle}", "")
                .replace("{joinedSummaries}", joinedSummaries);

        Exception last = null;
        for (int attempt = 1; attempt <= LLM_RETRY; attempt++) {
            try {
                String json = extractJson(llmService.generate(digestSystemPrompt, userPrompt, true));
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

    @Override
    public BookMetaDTO toBookMeta(List<String> chapterSummaries, BookDigestDTO digest) {
        BookMetaDTO meta = new BookMetaDTO();
        meta.setNotFound(false);

        String chapter0Title = "";
        String chapter0Author = "";
        String chapter0Description = "";
        if (chapterSummaries != null && !chapterSummaries.isEmpty()) {
            try {
                var node = objectMapper.readTree(extractJson(chapterSummaries.get(0)));
                chapter0Title = node.path("book_title").asText("");
                chapter0Author = node.path("author").asText("");
                chapter0Description = node.path("description").asText("");
            } catch (Exception e) {
                log.warn("【BookDigestService】第0章元数据解析失败: {}", e.getMessage());
            }
        }

        String digestTitle = digest == null ? null : digest.getBookTitle();
        String title = "";
        if (StringUtils.hasText(digestTitle) && !"未知".equals(digestTitle.trim())) {
            title = digestTitle.trim();
        } else if (StringUtils.hasText(chapter0Title) && !"未知".equals(chapter0Title.trim())) {
            title = chapter0Title.trim();
        } else if (StringUtils.hasText(digestTitle)) {
            title = digestTitle.trim();
        } else if (StringUtils.hasText(chapter0Title)) {
            title = chapter0Title.trim();
        }

        String author = StringUtils.hasText(chapter0Author) ? chapter0Author.trim() : "";
        String digestDescription = digest == null ? null : digest.getSearchDigest();
        String description = "";
        if (StringUtils.hasText(chapter0Description) && !"未知".equals(chapter0Description.trim())) {
            description = chapter0Description.trim();
        } else if (StringUtils.hasText(digestDescription)) {
            description = digestDescription.trim();
        } else if (StringUtils.hasText(chapter0Description)) {
            description = chapter0Description.trim();
        }

        meta.setTitle(StringUtils.hasText(title) ? title : "未知");
        meta.setAuthor(StringUtils.hasText(author) && !"未知".equals(author) ? author : "未知作者");
        meta.setDescription(description);
        if (digest != null && digest.getGenresAndTags() != null) {
            meta.setTags(digest.getGenresAndTags());
        }
        return meta;
    }

    public void submitSegmentTask(String segment, Semaphore semaphore, List<CompletableFuture<String>> futures){
        try {
            semaphore.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("摘要任务被中断", e);
        }

        // 派发给后台线程并行调用 DeepSeek，立刻拿到“凭证”
        CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
            try {
                return callForSummary(segment); // 这里是耗时的网络请求
            } finally {
                // 算完后归还通行证，唤醒主线程继续读下一段，同时 segment 文本被内存回收
                semaphore.release();
            }
        }, AI_EXECUTOR);

        // 凭证按读取顺序加入列表，保证最终结果不乱序
        futures.add(future);
    }
    private String callForSummary(String segment) {
        String content = segment == null ? "" : segment;
        if (content.length() > maxChapterChars) {
            int head = (int) (maxChapterChars * 0.6);
            int tail = maxChapterChars - head;
            content = content.substring(0, head)
                    + "\n……（中间正文已截断）……\n"
                    + content.substring(content.length() - tail);
        }
        if (!StringUtils.hasText(content)) {
            return "本段无可用正文。";
        }

        String userPrompt = chapterUserPromptTemplate
                .replace("{bookTitle}", "")
                .replace("{chapterTitle}", "")
                .replace("{chapterContent}", content);

        try {
            String summary = llmService.generate(chapterSystemPrompt, userPrompt, false);
            return StringUtils.hasText(summary) ? summary.trim() : "本段摘要为空。";
        } catch (Exception e) {
            log.warn("【BookDigestService】本段摘要失败: {}", e.getMessage());
            return "本段摘要生成失败。";
        }
    }

    @Override
    public Optional<BookDigestDTO> loadStoredDigest(String fileName) {
        return null;
    }

    private static String joinSummaries(List<String> summaries) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < summaries.size(); i++) {
            builder.append("【第").append(i + 1).append("段】\n")
                    .append(summaries.get(i) == null ? "" : summaries.get(i))
                    .append("\n\n");
        }
        return builder.toString().trim();
    }

    private static String extractJson(String raw) {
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
}
