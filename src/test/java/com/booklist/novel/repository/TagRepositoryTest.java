package com.booklist.novel.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class TagRepositoryTest {

    @Autowired
    TagRepository tagRepository;

    @Test
    void addTagTest(){

        String name = "科幻小说";

        System.out.println(tagRepository.addTag(name));

    }

    @Test
    void updateTagTest(){
        
    }
}
