package com.example.novel_ai_service.Service.Impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.example.novel_ai_service.Service.ILLMService;

import java.util.*;

@Service
@Slf4j
public class LLMServiceImpl implements ILLMService {

    @Value("${llm.api-key}")
    private String apiKey;

    @Value("${llm.api-url}")
    private String apiUrl;

    private final RestTemplate restTemplate = new RestTemplate(); // 简单起见直接new，或者配置一个Bean

    // 升级后的通用 generate 方法：接收人设（systemPrompt）和具体任务（userPrompt）
    public String generate(String systemPrompt, String userPrompt, boolean requireJson) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + apiKey);

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", "deepseek-chat");
        requestBody.put("temperature", 0.0);

        // 1. 动态组装 messages
        List<Map<String, String>> messages = new ArrayList<>();
        
        Map<String, String> systemMessage = new HashMap<>();
        systemMessage.put("role", "system");
        systemMessage.put("content", systemPrompt); // 动态传入系统指令
        messages.add(systemMessage);

        Map<String, String> userMessage = new HashMap<>();
        userMessage.put("role", "user");
        userMessage.put("content", userPrompt);    // 动态传入用户输入
        messages.add(userMessage);

        requestBody.put("messages", messages);

        // 2. 🌟 规范输出核心：如果需要 JSON 格式，直接在请求体里加一个控制参数
        if (requireJson) {
            Map<String, String> responseFormat = new HashMap<>();
            responseFormat.put("type", "json_object"); // 逼迫 DeepSeek 必须返回规范的 JSON 字符串
            requestBody.put("response_format", responseFormat);
        }

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(apiUrl, entity, Map.class);
            Map body = response.getBody();
            if (body != null) {
                List choices = (List) body.get("choices");
                if (choices != null && !choices.isEmpty()) {
                    Map firstChoice = (Map) choices.get(0);
                    Map message = (Map) firstChoice.get("message");
                    return (String) message.get("content");
                }
            }
        } catch (Exception e) {
            log.error("【AI微服务】调用大模型失败", e);
        }
        return "AI 模块暂时无法响应";
    }
}
