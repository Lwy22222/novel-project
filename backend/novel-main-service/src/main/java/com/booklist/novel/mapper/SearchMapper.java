package com.booklist.novel.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.model.response.BookTagNameVO;

import io.lettuce.core.dynamic.annotation.Param;

@Mapper
public interface SearchMapper extends BaseMapper<BookInfo>{

        @Select("<script>" +
            "SELECT book_id " +
            "FROM book_tag_relation " +
            "WHERE 1=1 " +
            
            // 1. 正向筛选：必须包含的标签
            "<if test='tagIds != null and tagIds.size() > 0'>" +
            "  AND tag_id IN " +
            "  <foreach collection='tagIds' item='id' open='(' separator=',' close=')'>" +
            "    #{id}" +
            "  </foreach> " +
            "</if>" +
            
            // 2. 反向筛选：绝对不能包含的标签（新增的排除逻辑）
            "<if test='excludeTagIds != null and excludeTagIds.size() > 0'>" +
            "  AND book_id NOT IN (" +
            "    SELECT DISTINCT book_id " +
            "    FROM book_tag_relation " +
            "    WHERE tag_id IN " +
            "    <foreach collection='excludeTagIds' item='exId' open='(' separator=',' close=')'>" +
            "      #{exId}" +
            "    </foreach> " +
            "  )" +
            "</if>" +
            
            // 3. 分组聚合计数
            "GROUP BY book_id " +
            "<if test='tagIds != null and tagIds.size() > 0'>" +
            "  HAVING COUNT(DISTINCT tag_id) = #{tagCount}" +
            "</if>" +
            
            "</script>"
        )
        public List<Long> selectBookIdsByTagIds(
                @Param("tagIds") List<Long> tagIds, 
                @Param("tagCount") int tagCount,
                @Param("excludeTagIds") List<Long> excludeTagIds // 新增排除参数
        );

        @Select("<script>" +
                "select r.book_id as bookId,"+
                "t.name as tagname "+
                "from book_tag_relation as r"+
                "inner join tag_info as t"+
                "on r.tag_id = t.id "+
                "where r.book_id in"+
                "<foreach collection = 'bookIds' item='bookId' open='(' separator=',' close=')'>"+
                " #{bookId}"+
                "</foreach>"+
                "</script>"
        )
        public List<BookTagNameVO> selectBatchBooksTagName(@Param("bookIds") List<Long> bookIds);
    
} 
