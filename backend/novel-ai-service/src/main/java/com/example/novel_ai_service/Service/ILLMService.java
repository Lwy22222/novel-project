package com.example.novel_ai_service.Service;

public interface ILLMService {

    public String generate(String systemPrompt, String userPrompt, boolean requireJson);
}


