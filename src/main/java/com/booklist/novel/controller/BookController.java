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
import com.booklist.novel.model.request.BookMetaDTO;
import com.booklist.novel.model.request.UserBookInteractionCreateDTO;
import com.booklist.novel.model.request.UserBookInteractionUpdateDTO;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookTagVO;
import com.booklist.novel.model.response.BookVO;
import com.booklist.novel.model.response.UserBookInteractionVO;
import com.booklist.novel.service.IBookAiService;
import com.booklist.novel.service.IUserBookInteractionService;
import com.booklist.novel.service.IUserBookTagService;
import com.booklist.novel.service.impl.BookServiceImpl;

import io.swagger.v3.oas.annotations.Operation;
import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;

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
    private final IUserBookInteractionService interactionService;
    private final IBookAiService iBookAiService;

    @GetMapping("/ai-draft")
    @Operation(summary = "获取 AI 自动填充的图书草稿")
    public Result getAiDraft(
            @RequestParam(value = "bookName", required = true) String bookName,
            @RequestParam(value = "author", required = false) String author) {
        
        // 直接调用你在 Service 里写好的那个方法！
        BookMetaDTO draft = iBookAiService.getAiDraft(bookName, author);
        
        // 封装统一返回对象（请根据你项目实际的 Result 类调整，比如 Result.success(draft)）
        return Result.success(draft);
    }

    // 添加一本书
    @PostMapping
    public Result register(@RequestBody BookDOT book) {
       int res = bookService.registerBook(book);
       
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
        int res = bookService.deleteBook(id);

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
    

    // ==================== 2. 书籍互动（Interaction）RESTful 接口 ====================

    /**
     * 添加一本书的互动记录（点赞/收藏/短评）
     * POST /books/interactions
     * 💡 思考：这里为什么不用 /books/{bookId}/interactions？
     * 因为你传入的 DTO 里面已经自带了 bookId 字段，为了避免路径参数与 DTO 字段重复冗余，直接 Post 到父级资源下是行业通用做法。
     */
    @PostMapping("/interactions")
    public Result addInteraction(@RequestBody UserBookInteractionCreateDTO createDTO) {
        Long interactionId = interactionService.addInteraction(createDTO);
        return Result.success(interactionId);
    }

    /**
     * 修改某条具体的互动记录
     * PUT /books/interactions
     * 💡 思考：因为你的 UpdateDTO 里面已经包含了主键 id，所以直接发往该路径，后端通过 DTO 里的 id 识别。
     */
    @PutMapping("/interactions")
    public Result updateInteraction(@RequestBody UserBookInteractionUpdateDTO updateDTO) {
        boolean success = interactionService.updateInteraction(updateDTO);
        return success ? Result.success("成功修改互动记录") : Result.error(ResultCode.UPDATE_FILED);
    }

    /**
     * 删除某条具体的互动记录
     * DELETE /books/interactions/{id}
     */
    @DeleteMapping("/interactions/{id}")
    public Result deleteInteraction(@PathVariable Long id) {
        boolean success = interactionService.deleteInteraction(id);
        return success ? Result.success("成功删除互动记录") : Result.error(ResultCode.UPDATE_FILED);
    }

    /**
     * 根据主键查询单条互动记录详情
     * GET /books/interactions/{id}
     */
    @GetMapping("/interactions/{id}")
    public Result selectInteractionById(@PathVariable Long id) {
        UserBookInteractionVO vo = interactionService.selectInteractionById(id);
        return Result.success(vo);
    }

    /**
     * 分页查询某本书下的所有互动记录列表
     * GET /books/{bookId}/interactions
     * 🌟 这是最迷人的标准 RESTful 路径！明确表达“获取指定书籍下的互动列表”
     */
    @GetMapping("/{bookId}/interactions")
    @NoAuth // 允许未登录所有人查看这本书的互动评论
    public Result listShowInteraction(
            @PathVariable Long bookId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Page<UserBookInteractionVO> interactionPage = interactionService.listShowInteraction(page, size, bookId);
        return Result.success(interactionPage);
    }
    

}
