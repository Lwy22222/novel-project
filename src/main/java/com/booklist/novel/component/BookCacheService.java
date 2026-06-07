package com.booklist.novel.component;

import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.mapper.BookMapper;

@Component
public class BookCacheService {
    @Autowired
    private BookMapper bookMapper;
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    public BookInfo getWithCache(Long id) {
        String cacheKey = "book:cache:" + id;
        BookInfo book = (BookInfo) redisTemplate.opsForValue().get(cacheKey);
        
        if (book == null) {
            book = bookMapper.selectById(id);
            if (book == null) {
                throw new BussinessException(ResultCode.BOOK_NOT_EXIST);
            }
            // 自动变热数据
            redisTemplate.opsForValue().set(cacheKey, book, 5, TimeUnit.MINUTES);
        }
        return book;
    }
}
