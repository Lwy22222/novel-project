package com.booklist.novel.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@TableName("user_book_interaction")
@AllArgsConstructor
@NoArgsConstructor
@Data
public class UserBookInteraction extends BaseEntity {
    private Long userId;
    private Long bookId;
    private Integer readingStatus;
    private Integer isRecommended;
    private String oneSentenceComment;

}
