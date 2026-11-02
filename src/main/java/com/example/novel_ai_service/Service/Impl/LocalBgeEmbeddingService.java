package com.example.novel_ai_service.Service.Impl;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;

import com.example.novel_ai_service.Service.IEmbeddingService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;

/**
 * 通过本地 Python + BGE 模型生成 512 维归一化向量。
 */
@Service
@ConditionalOnProperty(name = "embedding.enabled", havingValue = "true", matchIfMissing = true)
@Slf4j
public class LocalBgeEmbeddingService implements IEmbeddingService {

    private static final int DEFAULT_DIM = 512;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicBoolean ready = new AtomicBoolean(false);
    private final AtomicInteger requestSeq = new AtomicInteger();
    private final Object workerLock = new Object();

    @Value("${embedding.model-path:D:/Users/22222/ollama_model/dir}")
    private String modelPath;

    @Value("${embedding.python-executable:python}")
    private String pythonExecutable;

    @Value("${embedding.vector-size:512}")
    private int vectorSize = DEFAULT_DIM;

    @Value("classpath:scripts/bge_embed_worker.py")
    private Resource workerScript;

    private Path extractedScript;
    private Process worker;
    private BufferedWriter workerIn;
    private BufferedReader workerOut;

    @PostConstruct
    public void init() {
        try {
            extractedScript = extractWorkerScript();
        } catch (Exception e) {
            log.error("【Embedding】无法释放 embedding worker 脚本: {}", e.getMessage(), e);
        }
    }

    @PreDestroy
    public void shutdown() {
        ready.set(false);
        synchronized (workerLock) {
            closeQuietly();
        }
        if (extractedScript != null) {
            try {
                Files.deleteIfExists(extractedScript);
            } catch (IOException ignored) {
                // ignore
            }
        }
    }

    @Override
    public boolean isReady() {
        try {
            ensureWorker();
            return ready.get();
        } catch (Exception e) {
            log.warn("【Embedding】本地 BGE worker 未就绪: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public int vectorSize() {
        return vectorSize;
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        ensureWorker();
        synchronized (workerLock) {
            try {
                return embedLocked(texts);
            } catch (Exception e) {
                log.warn("【Embedding】worker 调用失败，尝试重启后重试: {}", e.getMessage());
                spawnWorker();
                try {
                    return embedLocked(texts);
                } catch (IOException retryError) {
                    throw new RuntimeException("调用本地 embedding 模型失败", retryError);
                }
            }
        }
    }

    private void ensureWorker() {
        if (ready.get() && worker != null && worker.isAlive()) {
            return;
        }
        synchronized (workerLock) {
            if (ready.get() && worker != null && worker.isAlive()) {
                return;
            }
            spawnWorker();
            log.info("【Embedding】本地 BGE worker 已就绪，模型={}, 维度={}", modelPath, vectorSize);
        }
    }

    private List<float[]> embedLocked(List<String> texts) throws IOException {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("id", requestSeq.incrementAndGet());
        request.put("texts", texts);
        workerIn.write(objectMapper.writeValueAsString(request));
        workerIn.write('\n');
        workerIn.flush();

        String line = workerOut.readLine();
        if (line == null) {
            throw new IOException("embedding worker 已退出");
        }
        JsonNode root = objectMapper.readTree(line);
        if (root.hasNonNull("error")) {
            throw new IOException(root.get("error").asText());
        }
        JsonNode vectorsNode = root.get("vectors");
        if (vectorsNode == null || !vectorsNode.isArray()) {
            throw new IOException("embedding worker 返回格式不正确: " + line);
        }
        List<float[]> vectors = new ArrayList<>(vectorsNode.size());
        for (JsonNode vectorNode : vectorsNode) {
            float[] values = new float[vectorNode.size()];
            for (int i = 0; i < vectorNode.size(); i++) {
                values[i] = (float) vectorNode.get(i).asDouble();
            }
            vectors.add(values);
        }
        return vectors;
    }

    private void spawnWorker() {
        closeQuietly();
        ready.set(false);
        if (!StringUtils.hasText(modelPath) || !Files.isDirectory(Path.of(modelPath))) {
            throw new IllegalStateException("embedding 模型目录不存在: " + modelPath);
        }
        ProcessBuilder builder = new ProcessBuilder(
                pythonExecutable,
                extractedScript.toAbsolutePath().toString(),
                "--model",
                Path.of(modelPath).toAbsolutePath().toString());
        builder.redirectErrorStream(false);
        builder.environment().put("PYTHONIOENCODING", "utf-8");
        builder.environment().put("PYTHONUTF8", "1");
        try {
            worker = builder.start();
            workerIn = new BufferedWriter(new OutputStreamWriter(worker.getOutputStream(), StandardCharsets.UTF_8));
            workerOut = new BufferedReader(new InputStreamReader(worker.getInputStream(), StandardCharsets.UTF_8));
            drainStderr(worker);
            String readyLine = workerOut.readLine();
            if (readyLine == null) {
                throw new IllegalStateException("embedding worker 未能输出就绪信号");
            }
            JsonNode root = objectMapper.readTree(readyLine);
            if (!"ready".equals(root.path("status").asText())) {
                throw new IllegalStateException("embedding worker 启动失败: " + readyLine);
            }
            if (root.has("dim")) {
                vectorSize = root.get("dim").asInt(DEFAULT_DIM);
            }
            ready.set(true);
        } catch (Exception e) {
            closeQuietly();
            throw new IllegalStateException("启动 embedding worker 失败", e);
        }
    }

    private Path extractWorkerScript() throws IOException {
        Path script = Files.createTempFile("bge_embed_worker", ".py");
        StreamUtils.copy(workerScript.getInputStream(), Files.newOutputStream(script));
        script.toFile().deleteOnExit();
        return script;
    }

    private void drainStderr(Process process) {
        Thread thread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.info("【Embedding worker】{}", line);
                }
            } catch (IOException ignored) {
                // process closed
            }
        }, "bge-embed-stderr");
        thread.setDaemon(true);
        thread.start();
    }

    private void closeQuietly() {
        try {
            if (workerIn != null) {
                workerIn.write("{\"cmd\":\"shutdown\"}\n");
                workerIn.flush();
            }
        } catch (Exception ignored) {
            // ignore
        }
        try {
            if (workerIn != null) {
                workerIn.close();
            }
        } catch (IOException ignored) {
            // ignore
        }
        try {
            if (workerOut != null) {
                workerOut.close();
            }
        } catch (IOException ignored) {
            // ignore
        }
        if (worker != null && worker.isAlive()) {
            worker.destroy();
            try {
                worker.waitFor(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (worker.isAlive()) {
                worker.destroyForcibly();
            }
        }
        worker = null;
        workerIn = null;
        workerOut = null;
    }
}
