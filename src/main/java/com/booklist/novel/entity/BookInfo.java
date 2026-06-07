package com.booklist.novel.entity;

import java.sql.Timestamp;

import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@TableName("book_info")
@NoArgsConstructor
@AllArgsConstructor
public class BookInfo extends BaseEntity {

    //这部分推荐人来改
    private String title;
    private String coverUrl;
    private String author;
    private Integer status;
    private Integer finishStatue;
    private String description;


    //这部分读者和推荐人都可以改，但这里需要加一个，安全认证，不能推荐一些不明链接
    private String sourceUrl;
    

    //这部分是统计之后再改
    private Float avgScore;
    private Integer viewCount;
    private Integer ratingCount;
    private Integer recommendCount;


    // 上传者的，只有上传者可以修改
    private Long uploader;


    public BookInfo(String title, String author){
        this.title = title;
        this.author = author;
    }

}
