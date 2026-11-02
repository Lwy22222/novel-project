package com.booklist.novel.entity;


import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("tag")
public class TagInfo extends BaseEntity {
    private String name;
    private Integer level;
    private Integer UseCount; 
    private String description;
    private Long uploader;



    public TagInfo(String name){
        this.name = name;
    }

}
