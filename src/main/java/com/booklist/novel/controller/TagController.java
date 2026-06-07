package com.booklist.novel.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.Result;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.TagInfo;
import com.booklist.novel.model.request.TagDOT;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.TagVO;
import com.booklist.novel.service.ITagService;
import com.booklist.novel.service.IUserBookTagService;

import lombok.AllArgsConstructor;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;



@RestController
@RequestMapping("/tags")
@AllArgsConstructor
public class TagController {

    private final ITagService tagService;
    private final IUserBookTagService userBookTagService;

    @GetMapping
    public Result selectList(@RequestParam String name) {
        List<TagVO> tagList=tagService.selectTag(name);
        return Result.success(tagList);
    }

    @PostMapping
    public Result addTag(@RequestBody TagInfo tagInfo) {
        boolean res = tagService.addTag(tagInfo);
        if(res == true) {
            return Result.success(tagInfo);
        }
        throw new BussinessException(ResultCode.TAG_ERROR);

    }

    @PostMapping("/{id}")
    public Result editTag(@PathVariable Long id,@RequestBody TagDOT tagInfo) {
        boolean res = tagService.editTag(id,tagInfo);
        if (res == true){
            return Result.success(tagInfo);
        }
        throw new BussinessException(ResultCode.TAG_ERROR);
    }

    @DeleteMapping("/{id}")
    public Result deleteTag(@PathVariable Long id) {
        boolean res = tagService.deleteTag(id);
        if (res == true){
            return Result.success(id);
        }
        throw new BussinessException(ResultCode.TAG_ERROR);
    }
    
    @GetMapping("/{id}/books")
    public Result getMethodName(
        @RequestParam(defaultValue = "0") int current,
        @RequestParam(defaultValue = "5") int size,
        @PathVariable("id") Long tagId) {
        IPage<BookListVO> bookList = userBookTagService.OneTagMuiltBook(current,size,tagId);
        return Result.success(bookList);
    }
    
    
}
