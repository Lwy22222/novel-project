package com.booklist.novel.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;


@Repository
public class UserBookTagRepository {

    @Autowired
    JdbcTemplate jdbcTemplate;

    public int addUserBookTag(Long userId, Long bookId, Long tagId){
        String sql = "insert into book_tag_relation (user_id,book_id,tag_id,status) values (?,?,?,0) on duplicate key update status = 0";

        return jdbcTemplate.update(sql,userId,bookId,tagId);

    }

    
}
