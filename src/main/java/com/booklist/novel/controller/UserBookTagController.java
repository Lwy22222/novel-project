package com.booklist.novel.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.Result;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.UserBookTagRelation;
import com.booklist.novel.model.request.TagBookDOT;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookTagVO;
import com.booklist.novel.model.response.RelationByOwnVO;
import com.booklist.novel.service.IUserBookTagService;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;


@RestController
@RequestMapping("/bookTagRelations")
@Deprecated
public class UserBookTagController {
    @Autowired
    IUserBookTagService userBookTagService;

    @PostMapping
    public Result addBookTag(@RequestBody TagBookDOT tagBookDOT) {
        
        boolean res = userBookTagService.addTagToBook(tagBookDOT.bookId(), tagBookDOT.tagId());
        if (res == true){
            return Result.success(tagBookDOT);
        }
        throw new BussinessException(ResultCode.RELATION_ERROE);
    }

    // 得到一本书对应的详细的标签数据
    @GetMapping("/{id}")
    public Result tagInfoByBook(@PathVariable Long bookId) {
        List<BookTagVO> res =userBookTagService.OneBookDetailTag(bookId);

        return Result.success(res);
    }
    
    // 用一个标签进行查询书的详细信息
    @GetMapping("/OneTagToMangBook")
    public Result getMethodName(
        @RequestParam(defaultValue = "0") int current,
        @RequestParam(defaultValue = "5") int size,
        @RequestParam Long tagId) {
        IPage<BookListVO> bookList = userBookTagService.OneTagMuiltBook(current,size,tagId);
        return Result.success(bookList);
    }

    //
    @GetMapping("/UserOwnRelation")
    public Result userOwnRelation(
        @RequestParam(defaultValue = "1") int current,
        @RequestParam(defaultValue = "5") int size,
        @RequestParam Long userId) {
        
        
        IPage<RelationByOwnVO> relationIpage = userBookTagService.showOwnRelation(current, size, userId);

            if (relationIpage == null)
            {
                Result.error(ResultCode.NOT_RESLUT);
            }
        return Result.success(relationIpage);
    }

    @PutMapping("/{id}")
    public Result editRelation(@PathVariable Long id,@RequestBody UserBookTagRelation relation) {
        
        boolean res = userBookTagService.editRelation(id,relation);
        if (res == true){
            return Result.success(relation);
        }
        return Result.error(ResultCode.UPDATE_FILED);
    }


    // 删除
    @DeleteMapping("/{id}")
    public Result deleteRelation(@PathVariable Long id){

        boolean res = userBookTagService.deleteRelation(id);
        if(res == true){
            return Result.success(id);
        }
        return Result.error(ResultCode.RELATION_ERROE);

    }
    
    
    
}
