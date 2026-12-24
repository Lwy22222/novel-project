package com.booklist.novel.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.booklist.novel.common.result.Result;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.service.IBookAiService;
import com.booklist.novel.service.IBookService;

import io.swagger.v3.oas.annotations.Operation;
import lombok.AllArgsConstructor;

@RestController
@RequestMapping("/ai")
@AllArgsConstructor
public class BookAiController {

    private final IBookAiService bookAiService;
    private final IBookService bookService;

    @GetMapping("/knowledge-books")
    @Operation(summary = "AI 语义找书")
    public Result searchKnowledgeBooks(@RequestParam("q") String query) {
        return Result.success(bookAiService.getKnowledgeBooks(query));
    }

    // upload a book function
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result AutoAnalyseLoadBook(@RequestParam("file") MultipartFile file) {
        if(file==null || file.isEmpty()){
            return Result.error(ResultCode.FILE_NULL);
        }
        return Result.success(bookService.uploadBook(file));
    }
    
}
