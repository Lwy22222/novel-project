package com.example.novel_ai_service.Service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.novel_ai_service.model.DTO.BookMetaDTO;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest // 这个注解会启动真实的 Spring 容器，读取真实的 application.yml 配置和 md 模板文件
public class BookAiServiceTest {

    @Autowired
    private IBookAiService bookAiService; // 注入真实的业务类

    // 🌟 注意：这里【完全不写】@Mock 或 @MockBean 了！
    // 这样 Spring 内部就会自动把真实的 LLMServiceImpl 组装进 bookAiService 里。

    @Test
    @DisplayName("真刀真枪联调大模型 - 正常补全流")
    public void testRealAutoFillBookSuccess() {
        // 1. 直接传入一本真实存在的知名小说
        String bookName = "诡秘之主";
        
        // 2. 真实发起网络请求调 DeepSeek
        System.out.println("🚀 [集成测试] 开始真实请求大模型补全《" + bookName + "》...");
        BookMetaDTO result = bookAiService.autoFillBook(bookName);
        
        // 3. 打印大模型真实返回的 description 内容，可以在控制台肉眼直观验证排版
        System.out.println("========== 真实大模型返回数据 ==========");
        System.out.println("书名: " + result.getTitle());
        System.out.println("作者: " + result.getAuthor());
        System.out.println("状态: " + result.getFinishStatue());
        System.out.println("AI描述内容: \n" + result.getDescription());
        System.out.println("=======================================");

        // 4. 断言验证：验证大模型吐出的数据是不是符合我们 Java 代码的清洗和校验规则
        assertNotNull(result);
        assertNotNull(result.getTitle(), "大模型吐出的 Title 不能为空");
        assertNotNull(result.getAuthor(), "大模型吐出的 Author 不能为空");
        assertNotNull(result.getFinishStatue(), "大模型吐出的状态不能为空");
        assertFalse(result.getNotFound(), "真的书不应该判定为 notFound");
        
        // 验证我们硬性要求的标签格式在 description 里是否存在
        assertTrue(result.getDescription().contains("【剧情摘要】"), "排版格式缺失剧情摘要");
        assertTrue(result.getDescription().contains("【人物关系】"), "排版格式缺失人物关系");
    }

    @Test
    @DisplayName("真刀真枪联调大模型 - 瞎编书名触发拦截熔断")
    public void testRealAutoFillBookNotFound() {
        // 1. 故意输入一串现实中绝对不存在的荒谬书名
        String fakeBook = "阿巴阿巴乱敲键盘写出来的无名天书123456";

        System.out.println("🚀 [集成测试] 开始使用虚假书名测试拦截逻辑...");

        // 2. 断言验证：大模型看到这个名字后，应当如期触发我们的 prompt 指令，
        // 判定 notFound=true，进而导致 Java 代码 throw 异常。
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            bookAiService.autoFillBook(fakeBook);
        });

        System.out.println("✅ 成功捕获预期内的异常，错误信息为: " + exception.getMessage());
        assertTrue(exception.getMessage().contains("我没有搜索到关于"), "异常提示词不匹配");
    }
}
