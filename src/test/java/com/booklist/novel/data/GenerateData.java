package com.booklist.novel.data;


import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.model.request.BookDOT;
import com.booklist.common.dto.BookMetaDTO;
import com.booklist.novel.service.IBookAiService;
import com.booklist.novel.service.IBookService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

@SpringBootTest
public class GenerateData {

    @Autowired
    private IBookAiService bookAiService;

    @Autowired
    private IBookService bookService;

    @BeforeEach
    public void setUpUserId() {
        // 模拟已登录的测试用户 ID 1L，规避 BaseContext 校验
        BaseContext.setCurrentId(1L);
        System.out.println("成功注入测试用户 ID: " + BaseContext.getCurrentId());
    }

    @AfterEach
    public void clearUserId() {
        BaseContext.removeCurrentId();
    }

    @Test
    public void batchSeedBooksFromFile() {
        System.out.println("🚀 ========== 开始从 books.txt 读取数据并批量生成 ==========");

        // 1. 读取 resources 目录下的 books.txt 文件
        ClassPathResource resource = new ClassPathResource("books.txt");

        if (!resource.exists()) {
            System.err.println("❌ 未找到 books.txt 文件，请检查 src/main/resources/ 目录下是否存在该文件！");
            return;
        }

        int successCount = 0;
        int failCount = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {

            String line;
            while ((line = reader.readLine()) != null) {
                // 过滤空行和以 # 开头的注释行
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                // 2. 解析每行数据（按逗号分隔：书名,作者）
                String[] parts = line.split(",");
                String title = parts[0].trim();
                String author = parts.length > 1 ? parts[1].trim() : null;

                try {
                    System.out.println("\n正在处理: 《" + title + "》" + (author != null ? " - " + author : ""));

                    // 3. 调 Service 拿 AI 草稿
                    BookMetaDTO draft = bookAiService.getAiDraft(title, author);

                    

                    // 💡 增加防御判空：如果 AI 返回 null 或者标记了 notFound 为 true，直接跳过
                    if (draft != null && !Boolean.TRUE.equals(draft.getNotFound())) {

                        // 4. 组装入库 Record（利用 Record 的全参构造函数）
                        BookDOT registerDTO = new BookDOT(
                            draft.getTitle(),
                            draft.getAuthor(),
                            null,                        // coverUrl (没有封面先传 null)
                            draft.getDescription(),      // 剧情摘要 + 人物关系
                            1,                           // status (系统状态，默认 1 表示正常)
                            draft.getFinishStatue(),     // 完结状态
                            draft.getTags()              // 标签列表
                        );

                        // 5. 真正写库
                        int success = bookService.registerBook(registerDTO);

                        if (success > 0) {
                            System.out.println("✅ 成功入库: 《" + title + "》");
                            successCount++;
                        }
                    } else {
                        System.err.println("⚠️ 未找到该图书元数据，跳过入库: 《" + title + "》");
                        failCount++;
                    }

                    // 💡 停 1.5 秒，保护大模型 API 频次限流
                    Thread.sleep(1500);

                } catch (Exception e) {
                    System.err.println("❌ 处理《" + title + "》失败/跳过，原因: " + e.getMessage());
                    failCount++;
                }
            }

        } catch (Exception e) {
            System.err.println("读取 books.txt 文件发生异常: " + e.getMessage());
        }

        System.out.println("\n🎉 ========== 批量入库完成！成功: " + successCount + " 本，失败/跳过: " + failCount + " 本 ==========");
    }
}