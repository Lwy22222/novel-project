package com.booklist.novel.model.request;

import java.util.List;

import org.springframework.data.domain.ExampleMatcher.MatchMode;

import lombok.Data;

@Data
public class SearchAdvanceDTO {
    private List<Long> includeTagIds;

    private List<Long> excludeTagIds;

    /**
     * 匹配模式
    */
    private MatchMode matchMode;
}
