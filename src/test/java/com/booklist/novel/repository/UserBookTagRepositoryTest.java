package com.booklist.novel.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
public class UserBookTagRepositoryTest {

    @Autowired
    UserBookTagRepository userBookTagRepository;


    @Test
    @Transactional
    void addUserBookTagTest(){
        long userId =1;
        long bookId =1;
        long tagId = 1;
        int res = userBookTagRepository.addUserBookTag(userId, bookId, tagId);
        System.out.println(res);
    }
}
