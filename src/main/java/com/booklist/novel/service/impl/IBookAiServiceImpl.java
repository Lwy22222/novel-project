package com.booklist.novel.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.feign.IAiBookClient;
import com.booklist.novel.mapper.BookMapper;
import com.booklist.novel.model.request.BookMetaDTO;
import com.booklist.novel.model.response.BookVO;
import com.booklist.novel.service.IBookAiService;

@Service
public class IBookAiServiceImpl implements IBookAiService {

    @Autowired
    private IAiBookClient aiClient; // 👈 注入 Feign 客户端

    @Autowired
    private BookMapper bookMapper; // 👈 注入你的 MyBatis-Plus Mapper


    @Override
    public BookMetaDTO getAiDraft(String bookName,String author) {
        Long userId = BaseContext.getCurrentId();
        if(userId == null || userId < 0){
            throw new BussinessException(ResultCode.USER_NOT_EXISTS);
        }
        LambdaQueryWrapper<BookInfo> wrapper  = new LambdaQueryWrapper<>();
        wrapper.eq(bookName != null, BookInfo::getTitle, bookName)
                .eq(author != null, BookInfo::getAuthor, author);
        
        BookInfo book = bookMapper.selectOne(wrapper);
        if(book != null){
            throw new BussinessException(ResultCode.REPEAT_BOOK);
        }

        BookMetaDTO draft = aiClient.generateDraft(bookName,author);
        return draft;
    }


    
}
