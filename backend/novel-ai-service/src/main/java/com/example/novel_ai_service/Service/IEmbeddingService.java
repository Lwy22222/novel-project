package com.example.novel_ai_service.Service;

import java.util.List;

public interface IEmbeddingService {

    boolean isReady();

    int vectorSize();

    List<float[]> embed(List<String> texts);
}
