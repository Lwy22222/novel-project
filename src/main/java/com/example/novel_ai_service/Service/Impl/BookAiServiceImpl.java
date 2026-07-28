package com.example.novel_ai_service.Service.Impl;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import com.example.novel_ai_service.Service.IBookAiService;
import com.example.novel_ai_service.Service.ILLMService;
import com.example.novel_ai_service.model.DTO.BookMetaDTO;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

@Service
@Slf4j
@RequiredArgsConstructor
public class BookAiServiceImpl implements IBookAiService {

    private final ILLMService llmService; // 注入底层大模型通道

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 1. 动态注入 Classpath 下的 Markdown 模板文件
    @Value("classpath:prompts/book_autofill.md")
    private Resource promptResource;

    private String systemPrompt;
    private String userPromptTemplate;

    // 2. 项目启动时，自动读取并拆分 Markdown 文件
    @PostConstruct
    public void init() {
        try {
            // 把整个 Markdown 读成一条完整的 String
            String fullContent = StreamUtils.copyToString(promptResource.getInputStream(), StandardCharsets.UTF_8);

            // 用二级标题切分
            String[] sections = fullContent.split("## ");
            for (String section : sections) {
                if (section.startsWith("SYSTEM_PROMPT")) {
                    this.systemPrompt = section.replace("SYSTEM_PROMPT\n", "").trim();
                } else if (section.startsWith("USER_PROMPT")) {
                    this.userPromptTemplate = section.replace("USER_PROMPT\n", "").trim();
                }
            }
            log.info("【BookAiService】图书补全 Markdown 模板解析成功！");
        } catch (IOException e) {
            log.error("【BookAiService】初始化 Prompt 模板失败", e);
            throw new RuntimeException("Prompt 资源文件读取失败");
        }
    }

    // 3. 升级后的业务方法（重载或直接修改入参支持 authorName，解决重名消歧）
    @Override
    public BookMetaDTO autoFillBook(String bookName, String authorName) {
        // 如果调用方传了作者名字，拼接到 Prompt 里做硬性约束，防止重名
        String authorConstraint = (authorName != null && !authorName.isEmpty()) 
            ? "，作者是：" + authorName 
            : "，如果存在同名小说，请默认选择知名度最高的一版。";

        // 🌟 4. 填坑：动态替换死的占位符
        String dynamicUserPrompt = this.userPromptTemplate
            .replace("{bookName}", bookName)
            .replace("{authorConstraint}", authorConstraint);

        try {
            log.info("【BookAiService】准备检索并自动补全书籍: {}", bookName);
            // 5. 调用通道，传入解析出来的 System Prompt 和动态替换后的 User Prompt
            String jsonResult = llmService.generate(this.systemPrompt, dynamicUserPrompt, true);

            // 6. 规范验证：尝试解析
            BookMetaDTO bookMeta = objectMapper.readValue(jsonResult, BookMetaDTO.class);
            
            // 🌟 7. 防幻觉校验：如果 AI 找不到这本书，及时阻断，抛出自定义异常！
            if (Boolean.TRUE.equals(bookMeta.getNotFound()) || bookMeta.getTitle() == null) {
                log.warn("【BookAiService】大模型判定小说《{}》不存在，触发拦截熔断", bookName);
                throw new RuntimeException("抱歉，我没有搜索到关于《" + bookName + "》的真实图书信息，已及时终止补全！");
            }
            
            // 字段完整性检查
            if (bookMeta.getAuthor() == null || bookMeta.getDescription() == null || bookMeta.getFinishStatue() == null) {
                throw new RuntimeException("大模型返回的数据字段不完整");
            }
            
            return bookMeta; // 精确命中，成功返回干净合规的 DTO

        } catch (Exception e) {
            log.error("【BookAiService】补全小说《{}》失败，原因为: {}", bookName, e.getMessage());
            
            // 8. 容错降级：如果是大模型确认“查无此书”的报错，继续向上抛出，让主要项目或前端能捕获报错提示
            if (e.getMessage() != null && e.getMessage().contains("我没有搜索到")) {
                throw new RuntimeException(e.getMessage());
            }
            
            // 格式损坏或超时的其他异常，返回默认的兜底数据，保证系统不雪崩
            BookMetaDTO fallback = new BookMetaDTO();
            fallback.setTitle(bookName);
            fallback.setAuthor("未知作者");
            fallback.setFinishStatue(0);
            fallback.setDescription("【剧情摘要】\n暂无简介\n\n【人物关系】\n暂无关系说明");
            fallback.setTags(List.of("其他")); // 赋予默认兜底标签，防止前端空指针崩溃
            return fallback;
        }
    }

    // 为了兼容你之前没有 authorName 的接口，可以写一个重载方法
    @Override
    public BookMetaDTO autoFillBook(String bookName) {
        return this.autoFillBook(bookName, null);
    }
}
