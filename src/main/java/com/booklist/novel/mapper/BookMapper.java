package com.booklist.novel.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booklist.novel.entity.BookInfo;

import io.lettuce.core.dynamic.annotation.Param;

@Mapper
public interface BookMapper extends BaseMapper<BookInfo> {
    
    @Update("update book_info set view_count=#{viewCount} where id=#{id}")
    void updateViewCount(@Param("id") Long id, @Param("viewCount") Integer viewCount);

    
} 