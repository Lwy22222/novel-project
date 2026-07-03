package com.booklist.novel.model.request;

import org.hibernate.validator.constraints.Range;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UserBookInteractionUpdateDTO {
    @NotNull(message = "UserBookInteraction ID 不能缺失")
    private Long id;

    private Integer readingStatus;

    private Integer isRecommended;

    private String oneSentenceComment;
}
