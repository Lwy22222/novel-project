package com.example.novel_ai_service.Service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import com.booklist.common.dto.BookMetaDTO;
import com.example.novel_ai_service.Service.Impl.BookDigestServiceImpl;
import com.example.novel_ai_service.dto.BookDigestDTO;

@ExtendWith(MockitoExtension.class)
class BookDigestServiceImplUnitTest {

    private static final String SAMPLE_NOVEL = """
            《测试小说》作者：测试

            第一章 开端
            少年林深进入秘境修炼。

            第二章 发展
            林深与师妹苏晚并肩对抗魔宗。

            第三章
            魔宗宗主现身，秘境崩塌。

            第四章
            林深封印魔宗，与苏晚结为道侣，HE。
            """;

    @Mock
    private ILLMService llmService;

    private BookDigestServiceImpl digestService;

    @BeforeEach
    void setUp() {
        digestService = new BookDigestServiceImpl(llmService);
        ReflectionTestUtils.setField(digestService, "chapterPromptResource",
                new ClassPathResource("prompts/chapter_summary.md"));
        ReflectionTestUtils.setField(digestService, "digestPromptResource",
                new ClassPathResource("prompts/book_digest.md"));
        digestService.init();
    }

    @Test
    @DisplayName("generateDigest 先提取第0章元数据，再按章返回摘要列表")
    void generateDigestReturnsChapterSummaries() {
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn("{\"book_title\":\"测试小说\",\"author\":\"测试\",\"description\":\"少年林深与苏晚的修真故事。\"}");
        when(llmService.generate(anyString(), anyString(), eq(false)))
                .thenReturn("本章林深推进剧情。");

        List<String> summaries = digestService.generateDigest(sampleFile(), null);

        assertEquals(5, summaries.size());
        assertTrue(summaries.get(0).contains("测试小说"));
        verify(llmService, times(1)).generate(anyString(), contains("《测试小说》作者：测试"), eq(true));
        verify(llmService, times(4)).generate(anyString(), anyString(), eq(false));
    }

    @Test
    @DisplayName("maxChapters 只处理前 N 章，第0章始终保留")
    void generateDigestHonorsMaxChapters() {
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn("{\"book_title\":\"测试小说\",\"author\":\"测试\",\"description\":\"简介\"}");
        when(llmService.generate(anyString(), anyString(), eq(false)))
                .thenReturn("短摘要");

        List<String> summaries = digestService.generateDigest(sampleFile(), 2);

        assertEquals(3, summaries.size());
        verify(llmService, times(1)).generate(anyString(), anyString(), eq(true));
        verify(llmService, times(2)).generate(anyString(), anyString(), eq(false));
    }

    @Test
    @DisplayName("buildBookDigest 调用大模型并解析为 BookDigestDTO")
    void buildBookDigestParsesStructuredJson() {
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn(validDigestJson());

        BookDigestDTO result = digestService.buildBookDigest(List.of("章摘要一", "章摘要二"));

        assertEquals("测试小说", result.getBookTitle());
        assertEquals("猫系受 x 犬系攻", result.getCharacterDynamics().getCpPattern());
        assertTrue(result.getSearchDigest().length() >= 10);
        verify(llmService).generate(anyString(), anyString(), eq(true));
    }

    @Test
    @DisplayName("模型把 JSON 包在 markdown 围栏里时仍能解析")
    void parseJsonWrappedInMarkdownFence() {
        when(llmService.generate(anyString(), anyString(), eq(true)))
                .thenReturn("```json\n" + validDigestJson() + "\n```");

        BookDigestDTO result = digestService.buildBookDigest(List.of("章摘要"));

        assertEquals("测试小说", result.getBookTitle());
    }

    @Test
    @DisplayName("空文件直接拒绝")
    void emptyFileThrows() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> digestService.generateDigest(file, null));

        assertEquals("上传文件不能为空", exception.getMessage());
    }

    private MockMultipartFile sampleFile() {
        return new MockMultipartFile(
                "file",
                "测试小说.txt",
                "text/plain",
                SAMPLE_NOVEL.getBytes(StandardCharsets.UTF_8));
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

    @Test
    @DisplayName("toBookMeta 用第0章作者简介和全书标签组装 BookMetaDTO")
    void toBookMetaUsesChapter0AndDigest() {
        BookDigestDTO digest = new BookDigestDTO();
        digest.setBookTitle("测试小说");
        digest.setGenresAndTags(List.of("修真", "救赎"));
        digest.setSearchDigest("全书检索摘要");

        BookMetaDTO meta = digestService.toBookMeta(
                List.of("{\"book_title\":\"测试小说\",\"author\":\"测试\",\"description\":\"少年林深与苏晚的修真故事。\"}"),
                digest);

        assertEquals("测试小说", meta.getTitle());
        assertEquals("测试", meta.getAuthor());
        assertEquals("少年林深与苏晚的修真故事。", meta.getDescription());
        assertEquals(List.of("修真", "救赎"), meta.getTags());
        assertEquals(false, meta.getNotFound());
    }
}
