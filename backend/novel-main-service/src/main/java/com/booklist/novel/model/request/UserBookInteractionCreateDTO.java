package com.booklist.novel.model.request;

import org.hibernate.validator.constraints.Range;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;


@Data
public class UserBookInteractionCreateDTO {

    @NotNull(message = "书籍ID不能为空")
    private Long bookId;

    @NotNull(message = "阅读状态不能为空")
    @Range(min = 0, max = 1, message = "阅读状态格式不正确（0:弃文, 1:已读）")
    private Integer readingStatus;

    @Range(min = 0, max = 1, message = "推荐状态格式不正确（0:不推荐, 1:推荐）")
    private Integer isRecommended;

    @Size(max = 150, message = "一句话点评不能超过100个字")
    private String oneSentenceComment;
}