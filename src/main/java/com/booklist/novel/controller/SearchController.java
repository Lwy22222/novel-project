package com.booklist.novel.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.booklist.novel.annotation.NoAuth;
import com.booklist.novel.common.result.Result;
import com.booklist.novel.model.request.SearchAdvanceDTO;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.service.ISearchAdvanceService;
import com.booklist.novel.service.impl.SearchAdvanceServiceImpl;

import io.swagger.v3.oas.annotations.parameters.RequestBody;
import lombok.AllArgsConstructor;

@RestController
@AllArgsConstructor
@RequestMapping("/search")
public class SearchController {

    private final ISearchAdvanceService searchService; 
    
    @PostMapping
    @NoAuth
    public Result advanceSearch(
            @RequestBody SearchAdvanceDTO searchCondition,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {

        Page<BookListVO> result =
                searchService.advanceSerBookTag(searchCondition, page, size);

        return Result.success(result);
    }
}
