package com.booklist.novel.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.booklist.novel.common.result.Result;
import com.booklist.novel.service.IBookAiService;

import io.swagger.v3.oas.annotations.Operation;
import lombok.AllArgsConstructor;

@RestController
@RequestMapping("/ai")
@AllArgsConstructor
public class BookAiController {

    private final IBookAiService bookAiService;

    @GetMapping("/knowledge-books")
    @Operation(summary = "AI 语义找书")
    public Result searchKnowledgeBooks(@RequestParam("q") String query) {
        return Result.success(bookAiService.getKnowledgeBooks(query));
    }
}
