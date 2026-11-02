package com.booklist.common.dto;

import java.util.List;

import lombok.Data;

/**
 * 主服务与 AI 服务之间传输的图书元数据。
 */
@Data
public class BookMetaDTO {
    private String title;
    private String author;
    private Integer finishStatue;
    private String description;
    private Boolean notFound = false;
    private List<String> tags;
}
