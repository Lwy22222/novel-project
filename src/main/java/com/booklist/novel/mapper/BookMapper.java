package com.booklist.novel.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booklist.novel.entity.BookInfo;

import io.lettuce.core.dynamic.annotation.Param;

@Mapper
public interface BookMapper extends BaseMapper<BookInfo> {
    
        @Update("update book_info set view_count=#{viewCount} where id=#{id}")
        void updateViewCount(@Param("id") Long id, @Param("viewCount") Integer viewCount);

        /*不要在这个时候update avrager_score!!!! */
        @Update("UPDATE book_info SET " +
        "rating_count = rating_count + #{ratingDelta}, " +
        "recommend_count = recommend_count + #{recommendDelta} " +
        "WHERE id = #{bookId}")
        int updateBookStatsAtomic(
                @Param("bookId") Long bookId,
                @Param("rating_count") Integer ratingDelta,  
                @Param("recommendDelta") Integer recommendDelta);
        
        @Select("SELECT " +
        "id, " +
        "title, " +
        "cover_url AS coverUrl, " + // 下划线转驼峰
        "author, " +
        "description, " +
        "source_url AS sourceUrl, " +
        "status, " +
        "finish_statue AS finishStatue, " + // 按照你数据库里的拼写
        "view_count AS viewCount, " +
        "rating_count AS ratingCount, " +
        "recommend_count AS recommendCount, " +
        "uploader, " +
        "create_time AS createTime, " +
        "update_time AS updateTime, " +
        // 唯一的 avg_score 来源：完全通过最新数据动态计算
        "COALESCE(recommend_count * 1.0 / NULLIF(rating_count, 0), 0.0) AS avg_score" + 
        " FROM book_info " + 
        "WHERE id = #{bookId}")
        BookInfo getdeteleBookInfo(@Param("bookId") Long bookId);



    
} 