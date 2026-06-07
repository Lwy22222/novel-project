package com.booklist.novel.repository;


import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.booklist.novel.entity.BookInfo;

@Repository
public class BookRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Boolean AddBook(String title,String author){

        String sql = "insert into book_info (title,author) values (?,?) on duplicate key update status = 1";

        int res = jdbcTemplate.update(sql,title,author);

        return res > 0;        
    }

    public BookInfo SelectBytitle(String title){
        String sql = "select * from book_info where title = ? and status = 1 ";
        try {
            return jdbcTemplate.queryForObject(sql, 
                new BeanPropertyRowMapper<>(BookInfo.class),
                title);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    public int updateBook(BookInfo book){
        StringBuilder sql = new StringBuilder("update book_info set ");
        List<Object> param  = new ArrayList<>();
        
        if (book.getAuthor()!= null){
            sql.append("author = ?, ");
            param.add(book.getAuthor());
        }
        
        if (book.getCoverUrl() != null){
            sql.append("cover_url = ?, ");
            param.add(book.getCoverUrl());
        }

        if (book.getSourceUrl()!= null){
            sql.append("source_url = ?, ");
            param.add(book.getSourceUrl());
        }
        
        if (book.getStatus() != null){
            sql.append("status = ?, ");
            param.add(book.getStatus());
        }

        if (book.getFinishStatue() != null){
            sql.append("finish_statue = ?, ");
            param.add(book.getStatus());
        }

        if (book.getAvgScore()!= null){
            sql.append("avgscore = ?, ");
            param.add(book.getAvgScore());
        }
        
        if (book.getRatingCount() != null){
            sql.append("rating_count = ?, ");
            param.add(book.getRatingCount());
        }

        if (book.getViewCount() != null){
            sql.append("view_count = ?, ");
            param.add(book.getViewCount());
        }

        if (book.getRecommendCount() != null){
            sql.append("recommend_count = ?, ");
            param.add(book.getRecommendCount());
        }

        sql.delete(sql.length() -2, sql.length());

        if (param.isEmpty()){
            return -1;
        }

        sql.append(" where id = ? ");
        param.add(book.getId());


        return jdbcTemplate.update(sql.toString(),param.toArray());

    }

}
