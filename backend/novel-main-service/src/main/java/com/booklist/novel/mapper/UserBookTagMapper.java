package com.booklist.novel.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;

import com.booklist.novel.entity.UserBookTagRelation;
import com.booklist.novel.model.response.BookTagVO;

@Mapper
public interface UserBookTagMapper extends BaseMapper<UserBookTagRelation>{
    
    @Select("SELECT t.id AS id, t.name AS name, COUNT(r.user_id) / (SELECT COUNT(*) FROM book_tag_relation WHERE book_id = #{bookId}) AS rate FROM book_tag_relation AS r INNER JOIN tag AS t ON t.id = r.tag_id WHERE r.book_id = #{bookId} GROUP BY t.id, t.name")
    List<BookTagVO> selectTagsByBookId(@Param("bookId") Long bookId);

    /*
        不选择inner join 的原因：
            1.大数据量 (百万级以上)：风险高。容易产生临时表，导致 CPU 飙升，甚至锁表。
            2.并发能力：较弱。复杂 SQL 占用数据库连接时间长。
            3.扩展性:差。分库分表后无法跨库 JOIN
     */
    // @Select("select b.id as Bookid, b.title as title,b.author as author,b.description as discription,b.coverUrl as coverUrl group_concat(t.name) as tagList from book_info as b inner join book_tag_relation as r on b.id=r.book_id inner join tag  as t on t.id =r.tag_id where r.tagId =#{tagId} group by b.id")
    // List<BookListDOV> selectBookByTagId(@Param("tagId") Long tagId);

    // 1. 分页获取打了某个标签的书籍 ID
    @Select("select book_id from book_tag_relation where tag_id = #{tagId} ")
    public IPage<Long> selectBookByTagId(IPage<Long> page, @Param("tagId") Long tagId);

    // 2. 批量获取这些书对应的标签名（核心：这里要拿 book_id 用来做分组）
    // 注意：去掉 group by，改为使用 IN 关键字，并使用 ${}
    @Select("<script>" +
            "SELECT DISTINCT r.book_id, t.name " +
            "FROM book_tag_relation r " +
            "INNER JOIN tag t ON r.tag_id = t.id " +
            "WHERE r.book_id IN " +
            "<foreach collection='bookIds' item='id' open='(' separator=',' close=')'>" +
            "  #{id}" +
            "</foreach>" +
            "</script>")
    public List<Map<String,Object>> selectTagNameByBookId(@Param("bookIds") List<Long> bookId);


    //这样写的缺点：
    //1.分页结果是“错”的（逻辑偏移）
    //2.笛卡尔积与索引压力
    //3.缺乏灵活性
    // @Select("select r.id as id, "+
    //         " b.title as title, "+
    //         " t.name as name "+
    //         " from book_tag_relation as r "+
    //         " inner join book_info as b on b.id = r.book_id "+
    //         " inner join tag as t on t.id = r.tag_id "+
    //         " where r.user_id = #{userId}")
    // public List<Map<String,Object>> selectByOwnId(@Param("userId") Long userId);

    // 得到对应的书的分页ID
    @Select("select DISTINCT book_id from book_tag_relation where user_id=#{userId} ")
    public IPage<Long> selectBookIdByUserId(IPage<Long> page,@Param("userId") Long userId);

    // 得到对应的标签的名称
    @Select("<script>"+
            "select r.id as id, "+
            "r.book_id as Book_id, "+
            "t.name as name "+
            "from book_tag_relation as r "+
            "inner join tag as t on t.id = r.tag_id "+
            "where r.book_id in "+
            "<foreach collection='bookIds' item='id' open='(' separator=',' close=')'> "+
            " #{id}"+
            "</foreach>"+
            "</script>"
    )
    public List<Map<String,Object>> selectTagNameByBookId1(@Param("bookIds") List<Long>bookIds);
} 