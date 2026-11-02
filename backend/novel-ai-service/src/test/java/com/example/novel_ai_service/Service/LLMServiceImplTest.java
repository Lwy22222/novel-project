package com.example.novel_ai_service.Service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// import static org.junit.jupiter.api.Assertions.assertNotNull;
// import static org.junit.jupiter.api.Assertions.assertNotEquals;

@SpringBootTest
class LLMServiceImplTest {

    @Autowired
    private ILLMService llmService; // 注入你的接口（Spring 会自动注入 LLMServiceImpl 实例）

    @Test
    void testGenerate_RealApi() {
        // // 1. 准备测试用的 Prompt
        // String prompt = "推荐一本好看的科幻小说，并用一句话说明推荐理由。";

        // // 2. 调用服务
        // String result = llmService.generate(prompt);

        // // 3. 打印结果到控制台
        // System.out.println("\n====== 大模型返回结果 ======");
        // System.out.println(result);
        // System.out.println("==========================\n");

        // // // 4. 断言验证（确保返回的内容不为空，且没有走异常降级逻辑）
        // // assertNotNull(result, "返回结果不应为空");
        // // assertNotEquals("AI 模块暂时无法响应", result, "调用大模型失败，走到了异常降级分支，请检查控制台报错日志！");
    }
}
