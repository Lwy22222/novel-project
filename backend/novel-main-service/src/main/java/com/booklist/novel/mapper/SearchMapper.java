package com.booklist.novel.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.model.response.BookTagNameVO;


@Mapper
public interface SearchMapper extends BaseMapper<BookInfo>{

        @Select("<script>" +
        "SELECT b.* FROM book_info b " +

        // 1. 包含标签逻辑：用 EXISTS 代替 IN
        "<if test='includeTagIds != null and includeTagIds.size() > 0'>" +
        "  <bind name='tagCount' value='includeTagIds.size()'/>" +
        "  INNER JOIN (" +
        "    SELECT r.book_id FROM book_tag_relation r " +
        "    WHERE r.tag_id IN " +
        "    <foreach collection='includeTagIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
        "    group by r.book_id "+
        "    HAVING COUNT(DISTINCT r.tag_id) = #{tagCount}" +
        "  ) t ON b.id = t.book_id " +
        "</if>" +

        "    where b.status = 1 "+

        // 2. 排除标签逻辑：用 NOT EXISTS
        "<if test='excludeTagIds != null and excludeTagIds.size() > 0'>" +
        "  AND NOT EXISTS (" +
        "    SELECT 1 FROM book_tag_relation x " +
        "    WHERE x.book_id = b.id AND x.tag_id IN " +
        "    <foreach collection='excludeTagIds' item='exId' open='(' separator=',' close=')'>#{exId}</foreach>" +
        "  ) " +
        "</if>" +

        "ORDER BY b.id DESC" +
        "</script>")
        IPage<BookInfo> selectPageByTagsALL(Page<BookInfo> page,
                                 @Param("includeTagIds") List<Long> includeTagIds,
                                 @Param("excludeTagIds") List<Long> excludeTagIds);
        //ANY                         
        @Select("<script>" +
        "SELECT b.* FROM book_info b " +

        // 1. 包含标签逻辑：用 EXISTS 代替 IN
        "<if test='includeTagIds != null and includeTagIds.size() > 0'>" +
        "  <bind name='tagCount' value='includeTagIds.size()'/>" +
        "  inner join (" +
        "    select r.book_id FROM book_tag_relation r " +
        "    WHERE r.tag_id IN " +
        "    <foreach collection='includeTagIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
        "    group by r.book_id"+
        "  ) t on t.book_id = b.id" +
        "</if>" +
        
        "     WHERE b.status = 1 " +
        // 2. 排除标签逻辑：用 NOT EXISTS
        "<if test='excludeTagIds != null and excludeTagIds.size() > 0'>" +
        "  AND NOT EXISTS (" +
        "    SELECT 1 FROM book_tag_relation x " +
        "    WHERE x.book_id = b.id AND x.tag_id IN " +
        "    <foreach collection='excludeTagIds' item='exId' open='(' separator=',' close=')'>#{exId}</foreach>" +
        "  ) " +
        "</if>" +

        "ORDER BY b.id DESC" +
        "</script>")
        IPage<BookInfo> selectPageByTagsANY(Page<BookInfo> page,
                                 @Param("includeTagIds") List<Long> includeTagIds,
                                 @Param("excludeTagIds") List<Long> excludeTagIds);
        
        
        @Select("<script>" +
                "select DISTINCT r.book_id as bookId,"+
                "t.name as tagname "+
                "from book_tag_relation as r "+
                "inner join tag as t "+
                "on r.tag_id = t.id "+
                "where r.book_id in "+
                "<foreach collection = 'bookIds' item='bookId' open='(' separator=',' close=')'>"+
                " #{bookId}"+
                "</foreach>"+
                "</script>"
        )
        public List<BookTagNameVO> selectBatchBooksTagName(@Param("bookIds") List<Long> bookIds);
    
} 
