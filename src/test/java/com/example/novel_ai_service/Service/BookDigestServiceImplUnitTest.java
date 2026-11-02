package com.example.novel_ai_service.Service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.novel_ai_service.Service.Impl.BookDigestServiceImpl;
import com.example.novel_ai_service.dto.BookDigestDTO;

@ExtendWith(MockitoExtension.class)
class BookDigestServiceImplUnitTest {

    private static final String SAMPLE_NOVEL = """
            《测试小说》作者：测试

            1、Chapter 1 开端
            少年林深进入秘境修炼。

            2、Chapter 2 发展
            林深与师妹苏晚并肩对抗魔宗。

            Chapter 3
            魔宗宗主现身，秘境崩塌。

            chapter 4
            林深封印魔宗，与苏晚结为道侣，HE。
            """;

    @Mock
    private ILLMService llmService;

    @TempDir
    Path tempDir;

    private Path sourceDir;
    private Path outputDir;
    private BookDigestServiceImpl digestService;

    @BeforeEach
    void setUp() throws Exception {
        sourceDir = tempDir.resolve("book");
        outputDir = tempDir.resolve("digests");
        Files.createDirectories(sourceDir);
        Files.writeString(sourceDir.resolve("《测试小说》作者：测试.txt"), SAMPLE_NOVEL, StandardCharsets.UTF_8);

        digestService = new BookDigestServiceImpl(llmService);
        ReflectionTestUtils.setField(digestService, "chapterPromptResource",
                new ClassPathResource("prompts/chapter_summary.md"));
        ReflectionTestUtils.setField(digestService, "digestPromptResource",
                new ClassPathResource("prompts/book_digest.md"));
        ReflectionTestUtils.setField(digestService, "sourceDir", sourceDir.toString());
        ReflectionTestUtils.setField(digestService, "outputDir", outputDir.toString());
        digestService.init();
    }

    @Test
    @DisplayName("按章调用大模型后写出结构化 JSON 文件")
    void generateDigestWritesStructuredJson() {
        when(llmService.generate(anyString(), anyString(), eq(false)))
                .thenReturn("本章林深推进剧情。");
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn(validDigestJson());

        BookDigestDTO result = digestService.generateDigest("《测试小说》作者：测试.txt", null);

        assertEquals("测试小说", result.getBookTitle());
        assertEquals(4, result.getGenresAndTags().size());
        assertEquals("猫系受 x 犬系攻", result.getCharacterDynamics().getCpPattern());
        assertTrue(result.getCharacterDynamics().getCharacterTropes().contains("矜贵猫猫"));
        assertEquals(2, result.getCharacterProfiles().getProtagonists().size());
        assertTrue(result.getSearchDigest().length() >= 10);
        assertTrue(Files.isRegularFile(outputDir.resolve("测试小说.json")));
        assertTrue(Files.isRegularFile(outputDir.resolve("测试小说.chapters.json")));
        verify(llmService, times(4)).generate(anyString(), anyString(), eq(false));
        verify(llmService).generate(anyString(), anyString(), eq(true));
    }

    @Test
    @DisplayName("maxChapters 只处理前 N 章")
    void generateDigestHonorsMaxChapters() {
        when(llmService.generate(anyString(), anyString(), eq(false)))
                .thenReturn("短摘要");
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn(validDigestJson());

        digestService.generateDigest("《测试小说》作者：测试.txt", 2);

        verify(llmService, times(2)).generate(anyString(), anyString(), eq(false));
    }

    @Test
    @DisplayName("存在章节检查点时跳过已摘要章节")
    void resumeSkipsSummarizedChapters() throws Exception {
        Files.createDirectories(outputDir);
        Files.writeString(outputDir.resolve("测试小说.chapters.json"), """
                {
                  "fileName": "《测试小说》作者：测试.txt",
                  "bookTitle": "测试小说",
                  "chapters": [
                    { "index": 1, "title": "1、Chapter 1 开端", "summary": "已有摘要一" },
                    { "index": 2, "title": "2、Chapter 2 发展", "summary": "已有摘要二" }
                  ]
                }
                """, StandardCharsets.UTF_8);

        when(llmService.generate(anyString(), anyString(), eq(false)))
                .thenReturn("新摘要");
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn(validDigestJson());

        digestService.generateDigest("《测试小说》作者：测试.txt", null);

        verify(llmService, times(2)).generate(anyString(), anyString(), eq(false));
    }

    @Test
    @DisplayName("模型把 JSON 包在 markdown 围栏里时仍能解析")
    void parseJsonWrappedInMarkdownFence() {
        when(llmService.generate(anyString(), anyString(), eq(false)))
                .thenReturn("章摘要");
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn("```json\n" + validDigestJson() + "\n```");

        BookDigestDTO result = digestService.generateDigest(null, 1);

        assertEquals("测试小说", result.getBookTitle());
    }

    @Test
    @DisplayName("能读回已经落盘的摘要")
    void loadStoredDigest() {
        when(llmService.generate(anyString(), anyString(), anyBoolean()))
                .thenAnswer(invocation -> {
                    boolean json = invocation.getArgument(2);
                    return json ? validDigestJson() : "章摘要";
                });

        digestService.generateDigest("《测试小说》作者：测试.txt", 1);
        Optional<BookDigestDTO> stored = digestService.loadStoredDigest("《测试小说》作者：测试.txt");

        assertTrue(stored.isPresent());
        assertEquals("测试小说", stored.get().getBookTitle());
    }

    @Test
    @DisplayName("只传书名时也能匹配《书名》作者：xxx.txt")
    void generateDigestMatchesByBookTitle() {
        when(llmService.generate(anyString(), anyString(), eq(false)))
                .thenReturn("章摘要");
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn(validDigestJson());

        BookDigestDTO result = digestService.generateDigest("测试小说", 1);

        assertEquals("测试小说", result.getBookTitle());
    }

    @Test
    @DisplayName("拒绝跳出源目录的文件名")
    void rejectsPathTraversal() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> digestService.generateDigest("../secret.txt", 1));

        assertEquals("非法文件路径", exception.getMessage());
    }

    @Test
    @DisplayName("找不到文件时给出明确错误")
    void missingFileThrows() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> digestService.generateDigest("不存在.txt", 1));

        assertTrue(exception.getMessage().contains("找不到小说文件"));
    }

    @Test
    @DisplayName("未生成过的摘要读取为空")
    void loadMissingDigestIsEmpty() {
        assertFalse(digestService.loadStoredDigest("《测试小说》作者：测试.txt").isPresent());
    }

    private String validDigestJson() {
        return """
                {
                  "book_title": "测试小说",
                  "genres_and_tags": ["修真", "强强", "HE", "救赎"],
                  "character_dynamics": {
                    "cp_pattern": "猫系受 x 犬系攻",
                    "character_tropes": ["矜贵猫猫", "忠诚大狗", "护短攻"],
                    "interaction_style": "攻极尽宠溺护短，受表面疏离只在对方面前卸力。"
                  },
                  "character_profiles": {
                    "protagonists": [
                      {
                        "name": "林深",
                        "role_type": "主攻",
                        "personality_traits": ["坚韧", "护短"],
                        "trope_labels": ["忠诚大狗"],
                        "summary": "少年修士，把苏晚护在身前。"
                      },
                      {
                        "name": "苏晚",
                        "role_type": "主受",
                        "personality_traits": ["清冷", "依赖"],
                        "trope_labels": ["矜贵猫猫"],
                        "summary": "同门师妹，只对林深露出软肋。"
                      }
                    ],
                    "supporting_characters": "同门师兄弟",
                    "antagonists": "魔宗宗主"
                  },
                  "plot_summary": {
                    "core_conflict": "正魔对峙下两人把命交给彼此",
                    "beginning": "秘境相遇",
                    "development": "并肩时关系升温",
                    "climax": "秘境崩塌时互相托底",
                    "ending": "结为道侣，HE"
                  },
                  "search_digest": "猫系受苏晚 x 犬系攻林深，秘境里把软肋交给对方，最终 HE。这段检索摘要用于验证字段存在。"
                }
                """;
    }
}
