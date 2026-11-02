package com.example.novel_ai_service.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 按章节切分后的文本块。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChapterText {
    /** 切分顺序，从 1 开始 */
    private int index;
    /** 标题中解析出的章节号，解析失败时为 0 */
    private int chapterNo;
    private String title;
    private String content;
}
