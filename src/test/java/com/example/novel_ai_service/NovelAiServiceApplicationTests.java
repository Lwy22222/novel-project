package com.example.novel_ai_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "embedding.enabled=false")
class NovelAiServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
