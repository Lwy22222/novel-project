package com.example.novel_ai_service.Service.Impl;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.example.novel_ai_service.Service.IEmbeddingService;

@Service
@ConditionalOnProperty(name = "embedding.enabled", havingValue = "false")
public class DisabledEmbeddingService implements IEmbeddingService {

    @Override
    public boolean isReady() {
        return false;
    }

    @Override
    public int vectorSize() {
        return 512;
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        throw new IllegalStateException("embedding 已禁用");
    }
}
