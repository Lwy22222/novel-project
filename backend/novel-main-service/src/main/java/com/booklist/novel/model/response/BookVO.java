package com.booklist.novel.model.response;

import java.util.List;

public record BookVO(
    Long id,
    String title,
    String coverUrl,
    String author,
    Integer finishStatue,
    String description,
    String sourceUrl,
    Float avgScore,
    Integer viewCount,
    Integer ratingCount,
    Integer recommendCount,
    List<BookTagVO> tagList) {

}
