package com.booklist.novel.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.booklist.novel.annotation.NoAuth;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.Result;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.entity.UserBookTagRelation;
import com.booklist.novel.model.request.BookDOT;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookTagVO;
import com.booklist.novel.model.response.BookVO;
import com.booklist.novel.service.IUserBookTagService;
import com.booklist.novel.service.impl.BookServiceImpl;

import lombok.AllArgsConstructor;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;




@RestController
@RequestMapping("/books")
@AllArgsConstructor
public class BookController {

    
    private final BookServiceImpl bookService;
    private final IUserBookTagService userBookTagService;

    // 添加一本书
    @PostMapping
    public Result register(@RequestBody BookInfo book) {
       int res = bookService.registerBook(book.getTitle(), book.getAuthor());
       
       if (res ==  0){

            return Result.error(ResultCode.REGISTER_ERROR);
       }

        return Result.success(book); 

    }


    //修改一本书
    @PutMapping("/{id}")
    public Result editBookById(@PathVariable Long id, @RequestBody BookDOT entity) {
       int res = bookService.editeBook(id,entity);

        if (res > 0){
            return Result.success("成功修改！！");
        }
        
        return Result.error(ResultCode.UPDATE_FILED);
    }


    //删除一本书
    @DeleteMapping("/{id}")
    public Result deleteBookById(@PathVariable Long id,@RequestBody BookDOT bookentity) {
        int res = bookService.deleteBook(id,bookentity);

        if (res > 0){
            return Result.success("成功删除！！");
        }
        
        return Result.error(ResultCode.UPDATE_FILED);
    }


    // 根据书的名称或者作者的名称去查询书
    @GetMapping
    @NoAuth  // 允许所有人看书，直接放行！
    public Result listBook(
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(required = false) String title,
        @RequestParam(required = false) String author) {
        Page<BookListVO> bookPage = bookService.getBookPage(page, size, title,author);
        return Result.success(bookPage);
    }

    // 得到一本书的详细内容
    @NoAuth  // 允许所有人看书，直接放行！
    @GetMapping("/{id}")
    public Result bookDetail(@PathVariable Long id) {
        BookVO bookRespose = bookService.getBookDetail(id);
        return Result.success(bookRespose);
    }

    // 得到这本书的详细的标签
    @GetMapping("/{id}/tags")
    public Result tagInfoByBook(@PathVariable("id") Long bookId) {
        List<BookTagVO> res =userBookTagService.OneBookDetailTag(bookId);
        return Result.success(res);
    }
    
    // 给书添加一些标签
    @PostMapping("/{bookId}/tags/{tagId}")
    public Result addBookTag(@PathVariable Long bookId,@PathVariable Long tagId) {
        
        boolean res = userBookTagService.addTagToBook(bookId,tagId);
        if (res == true){
            return Result.success("成功添加书籍标签");
        }
        throw new BussinessException(ResultCode.RELATION_ERROE);
    }

    // 编辑
    @PutMapping("/{id}/tags")
    public Result editRelation(@PathVariable Long id,@RequestBody UserBookTagRelation relation) {
        
        boolean res = userBookTagService.editRelation(id,relation);
        if (res == true){
            return Result.success(relation);
        }
        return Result.error(ResultCode.UPDATE_FILED);
    }


    // 删除
    @DeleteMapping("/{id}/tags")
    public Result deleteRelation(@PathVariable Long id){

        boolean res = userBookTagService.deleteRelation(id);
        if(res == true){
            return Result.success(id);
        }
        return Result.error(ResultCode.RELATION_ERROE);

    }
    
    

}
