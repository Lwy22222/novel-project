package com.booklist.novel.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.mapper.BookMapper;

@SpringBootTest
public class BookServiceTest {

    @Autowired
    BookMapper bookMapper;
    
    @Test
    void mockData() {
        long id = 0;
        for (int i = 1; i <= 50; i++) {
        BookInfo book = new BookInfo();
        book.setTitle("不写接口我也能造-" + i);
        book.setAuthor("倔强的开发者");
        book.setUploader(id);
        // ... 其他字段
        bookMapper.insert(book); // 每一行都要发一次请求给数据库
    }
}
}
