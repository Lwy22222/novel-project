package com.example.novel_ai_service.Service.Impl;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.example.novel_ai_service.Service.IEmbeddingService;
import com.example.novel_ai_service.Service.IKnowledgeIndexService;
import com.example.novel_ai_service.dto.BookDigestDTO;
import com.example.novel_ai_service.vector.DigestKnowledgeMapper;
import com.example.novel_ai_service.vector.KnowledgeIndexResult;
import com.example.novel_ai_service.vector.KnowledgePoint;
import com.example.novel_ai_service.vector.KnowledgeSearchHit;
import com.example.novel_ai_service.vector.QdrantVectorStore;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class KnowledgeIndexServiceImpl implements IKnowledgeIndexService, ApplicationRunner {

    private final IEmbeddingService embeddingService;
    private final QdrantVectorStore qdrantVectorStore;

    @Value("${book.digest.output-dir:./data/digests}")
    private String digestDir;

    @Value("${embedding.index-on-startup:false}")
    private boolean indexOnStartup;

    @Value("${embedding.index-on-startup-file:破云}")
    private String indexOnStartupFile;

    @Value("${embedding.index-on-startup-book-id:6}")
    private Long indexOnStartupBookId;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    @Override
    public void run(ApplicationArguments args) {
        if (!indexOnStartup) {
            return;
        }
        if (!embeddingService.isReady()) {
            log.warn("【KnowledgeIndex】启动时跳过入库：embedding worker 未就绪");
            return;
        }
        try {
            BookDigestDTO digest = readDigest(findDigestFile(indexOnStartupFile));
            KnowledgeIndexResult result = indexDigest(indexOnStartupBookId, digest);
            log.info("【KnowledgeIndex】启动入库完成: bookId={} 《{}》 {} 条",
                    result.getBookId(), result.getBookTitle(), result.getPointCount());
        } catch (Exception e) {
            log.error("【KnowledgeIndex】启动入库失败: {}", e.getMessage(), e);
        }
    }

    @Override
    public KnowledgeIndexResult indexDigest(String fileName) {
        throw new IllegalArgumentException("按文件名入库缺少 bookId，请调用 indexDigest(bookId, digest)");
    }

    @Override
    public KnowledgeIndexResult indexDigest(Long bookId, BookDigestDTO digest) {
        if (bookId == null || bookId <= 0) {
            throw new IllegalArgumentException("bookId 不能为空");
        }
        if (digest == null) {
            throw new IllegalArgumentException("摘要不能为空");
        }
        List<KnowledgePoint> points = DigestKnowledgeMapper.fromDigest(bookId, digest);
        if (points.isEmpty()) {
            throw new IllegalArgumentException("摘要没有可入库的内容: bookId=" + bookId);
        }
        log.info("【KnowledgeIndex】按 bookId={} 入库《{}》，共 {} 条",
                bookId, digest.getBookTitle(), points.size());
        return upsertPoints(bookId, digest, points);
    }

    private KnowledgeIndexResult upsertPoints(Long bookId, BookDigestDTO digest, List<KnowledgePoint> points) {
        List<String> texts = new ArrayList<>(points.size());
        for (KnowledgePoint point : points) {
            texts.add(point.getEmbedText() == null ? "" : point.getEmbedText());
        }
        List<float[]> vectors = embeddingService.embed(texts);
        if (vectors.size() != points.size()) {
            throw new IllegalStateException("embedding 数量与知识切片数量不一致");
        }

        qdrantVectorStore.ensureCollection(embeddingService.vectorSize());
        List<Map<String, Object>> qdrantPoints = new ArrayList<>(points.size());
        List<Long> ids = new ArrayList<>(points.size());
        for (int i = 0; i < points.size(); i++) {
            KnowledgePoint point = points.get(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", point.getId());
            item.put("vector", toList(vectors.get(i)));
            item.put("payload", point.getPayload());
            qdrantPoints.add(item);
            ids.add(point.getId());
        }
        qdrantVectorStore.upsert(qdrantPoints);
        log.info("【KnowledgeIndex】《{}》已写入 {}，共 {} 条", digest.getBookTitle(),
                qdrantVectorStore.collectionName(), points.size());
        return KnowledgeIndexResult.builder()
                .collection(qdrantVectorStore.collectionName())
                .bookId(bookId)
                .bookTitle(digest.getBookTitle())
                .pointCount(points.size())
                .ids(ids)
                .build();
    }

    @Override
    public List<KnowledgeSearchHit> search(String query, Integer limit, String type) {
        if (!StringUtils.hasText(query)) {
            throw new IllegalArgumentException("检索内容不能为空");
        }
        if (!embeddingService.isReady()) {
            throw new IllegalStateException("本地 embedding 模型尚未就绪");
        }
        qdrantVectorStore.ensureCollection(embeddingService.vectorSize());
        float[] vector = embeddingService.embed(List.of(query.trim())).get(0);
        return qdrantVectorStore.search(vector, limit == null ? 5 : limit, type);
    }

    @Override
    public List<Map<String, Object>> listIndexedPoints() {
        return qdrantVectorStore.scrollAll(64);
    }

    private BookDigestDTO readDigest(Path file) {
        try {
            return objectMapper.readValue(file.toFile(), BookDigestDTO.class);
        } catch (IOException e) {
            throw new RuntimeException("读取摘要失败: " + file, e);
        }
    }

    private Path findDigestFile(String fileName) {
        String requested = fileName == null ? "" : fileName.trim();
        //如果没有输出 应该是抛出异常 而不是直接用别的名称
        if (!StringUtils.hasText(requested)) {
            requested = "破云";
        }
        String needle = stripDigestName(requested);
        Path matched = null;
        int hits = 0;
        List<Path> tried = new ArrayList<>();
        //这里应该是一个固定的目录 而不是这么搞备选目录，去这个目录下面去找是否有这个文件
        //需要去digests里去找对应的file
        for (Path dir : digestDirCandidates()) {
            if (!Files.isDirectory(dir)) {
                continue;
            }
            tried.add(dir);
            for (Path json : listDigestFiles(dir)) {
                String base = stripDigestName(json.getFileName().toString());
                if (base.equals(needle) || base.contains(needle) || needle.contains(base)) {
                    hits++;
                    matched = json;
                    if (base.equals(needle)) {
                        return json;
                    }
                }
            }
        }
        if (hits == 1 && matched != null) {
            return matched;
        }
        throw new IllegalArgumentException("找不到摘要 JSON: " + requested + "，已尝试目录: " + tried);
    }

    private List<Path> digestDirCandidates() {
        List<Path> candidates = new ArrayList<>();
        Path userDir = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        if (StringUtils.hasText(digestDir)) {
            Path configured = Path.of(digestDir.trim());
            addCandidate(candidates, configured.isAbsolute() ? configured : userDir.resolve(configured));
        }
        Path current = userDir;
        for (int i = 0; i < 8 && current != null; i++) {
            addCandidate(candidates, current.resolve("data/digests"));
            addCandidate(candidates, current.resolve("novel-ai-service/data/digests"));
            addCandidate(candidates, current.resolve("noval/data/digests"));
            current = current.getParent();
        }
        return candidates;
    }

    private List<Path> listDigestFiles(Path dir) {
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = DirectoryStreamFilter.jsonFiles(dir)) {
            for (Path path : stream) {
                String name = path.getFileName().toString();
                if (name.endsWith(".chapters.json")) {
                    continue;
                }
                files.add(path);
            }
        } catch (IOException e) {
            throw new RuntimeException("扫描摘要目录失败: " + dir, e);
        }
        return files;
    }

    private static void addCandidate(List<Path> candidates, Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        if (!candidates.contains(normalized)) {
            candidates.add(normalized);
        }
    }

    private static String stripDigestName(String name) {
        if (name == null) {
            return "";
        }
        String stripped = name.replaceAll("(?i)\\.json$", "");
        stripped = stripped.replace("《", "").replace("》", "");
        return stripped.trim();
    }

    private static List<Float> toList(float[] vector) {
        List<Float> values = new ArrayList<>(vector.length);
        for (float value : vector) {
            values.add(value);
        }
        return values;
    }

    /**
     * DirectoryStream 的 glob 过滤抽成小类型，避免 Impl 里堆静态 import。
     */
    private static final class DirectoryStreamFilter {
        private DirectoryStreamFilter() {
        }

        static DirectoryStream<Path> jsonFiles(Path dir) throws IOException {
            return Files.newDirectoryStream(dir, "*.json");
        }
    }
}
