package com.booklist.novel.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;



@SpringBootTest
public class UserBookTagTest {
    @Autowired
    IUserBookTagService userBookTagService;

    @Test
    void OneBookDetailTagTest(){
        long id = 2;
        userBookTagService.OneBookDetailTag(id);
    }

    @Test
    void OneTagMuiltBookTest(){
        long id = 2;
        userBookTagService.OneTagMuiltBook(1, 10, id);
    }

    @Test
    void showOwnRelationTest(){
        long id = 18;
        userBookTagService.showOwnRelation(1, 5, id);

    }


}
