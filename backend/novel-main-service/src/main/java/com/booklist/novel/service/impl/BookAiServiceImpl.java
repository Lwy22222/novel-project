package com.booklist.novel.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.BookInfo;
import com.booklist.common.feign.IAiBookClient;
import com.booklist.novel.mapper.BookMapper;
import com.booklist.novel.mapper.UserBookTagMapper;
import com.booklist.common.dto.BookMetaDTO;
import com.booklist.common.dto.KnowledgeSearchHitDTO;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.service.IBookAiService;

@Service
public class BookAiServiceImpl implements IBookAiService {

    @Autowired
    private IAiBookClient aiClient; // 👈 注入 Feign 客户端

    @Autowired
    private BookMapper bookMapper; // 👈 注入你的 MyBatis-Plus Mapper

    @Autowired
    private UserBookTagMapper userBookTagMapper;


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

    @Override
    public List<BookListVO> getKnowledgeBooks(String descripion){
        Long userId = BaseContext.getCurrentId();
        if(userId == null || userId<0){
            throw new BussinessException(ResultCode.UNAUTHORIZED);
        }
        if (descripion == null || descripion.isBlank()) {
            throw new BussinessException(ResultCode.INVALID_PARAMETER);
        }
        List<KnowledgeSearchHitDTO> result = aiClient.searchKnowledge(descripion, 20, null);
        if(result == null || result.isEmpty()){
            return List.of();
        }

        Set<String> titles = new LinkedHashSet<>();
        for(KnowledgeSearchHitDTO hit: result){
            Object title = hit.getPayload() == null ? null : hit.getPayload().get("book_title");
            if(title instanceof String t && !t.isBlank()){
                titles.add(t.trim());
            }
            if(titles.size()>8){
                break;
            }
        }
        if(titles.size()<=0){
            return List.of();
        }

        LambdaQueryWrapper<BookInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(BookInfo::getTitle, titles);
        List<BookInfo> books = bookMapper.selectList(wrapper);
        
        List<Long> bookIds = books.stream().map(BookInfo::getId).toList();

        if(bookIds.isEmpty()){
            return List.of();
        }
        Map<Long,List<String>> bookIdTagMap = new HashMap<>();
        List<Map<String,Object>> rows = userBookTagMapper.selectTagNameByBookId(bookIds);
        if (rows == null) {
            rows = List.of();
        }
        for (Map<String,Object> row : rows) {
            Long bookId = ((Number)row.get("book_id")).longValue();
            String tag = (String)row.get("name");

            List<String> tags = bookIdTagMap.get(bookId);
            if(tags == null){
                tags = new ArrayList<>();
                bookIdTagMap.put(bookId, tags);
            }

            tags.add(tag);
        }

        Map<String,BookInfo> bookMap = new HashMap<>();
        for(BookInfo book:books){
            bookMap.put(book.getTitle(), book);
        }

        List<BookListVO> res = new ArrayList<>();
        for(String title:titles){
            BookInfo book = bookMap.get(title); 
            if(book == null){
                continue;
            }
            res.add(new BookListVO(book.getId(),
                            book.getTitle(),
                            book.getAuthor(),
                            book.getDescription(),
                            book.getCoverUrl(),
                            bookIdTagMap.getOrDefault(book.getId(), List.of())));
        }
        return res;
    }    
}
