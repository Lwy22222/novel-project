package com.booklist.novel.entity;



import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("book_tag_relation")
public class UserBookTagRelation extends BaseEntity{
    private Long userId;
    private Long bookId;
    private Long tagId;

}
