package com.booklist.novel.repository;



import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.booklist.novel.entity.BookInfo;

@SpringBootTest
public class BookRepositoryTest {

    @Autowired
    BookRepository bookRepository;


    @Test
    @Transactional
    void updateBookTest(){
        BookInfo book = new BookInfo();
        long id = 1;
        book.setId(id);
        book.setRecommendCount(0);
        int res = bookRepository.updateBook(book);
        System.out.println(res);

    }
}
