package com.booklist.novel.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.booklist.novel.annotation.NoAuth;
import com.booklist.novel.common.result.Result;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.service.IBookAiService;

import lombok.AllArgsConstructor;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;


@RestController
@RequestMapping("/ai/tool")
@AllArgsConstructor
public class BookAiService {


    private final IBookAiService bookAiService;

    @NoAuth
    @GetMapping("/KownledgeBooks")
    public Result getKownledgeBooks(@RequestParam String param) {
        
        List<BookListVO>  result = bookAiService.getKnowledgeBooks(param);
        return Result.success(result);
    }
    
}
