package com.example.novel_ai_service.splitter;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.novel_ai_service.model.ChapterText;

/**
 * 按章节标题切分网文 TXT。兼容本仓库《破云》中的三种标题：
 * <ul>
 *   <li>{@code 1、Chapter 1 ...}</li>
 *   <li>{@code Chapter 89}</li>
 *   <li>{@code chapter 155}</li>
 * </ul>
 */
public final class ChapterSplitter {

    private static final Pattern CHAPTER_HEADER = Pattern.compile(
            "^(?:\\d+[、,.．]\\s*)?Chapter\\s+(\\d+)\\b.*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private ChapterSplitter() {
    }

    public static List<ChapterText> split(String rawText) {
        List<ChapterText> chapters = new ArrayList<>();
        if (rawText == null || rawText.isBlank()) {
            return chapters;
        }

        String[] lines = rawText.split("\\r?\\n", -1);
        String currentTitle = null;
        int currentChapterNo = 0;
        StringBuilder body = new StringBuilder();

        for (String line : lines) {
            Matcher matcher = CHAPTER_HEADER.matcher(line.trim());
            if (matcher.matches()) {
                flushChapter(chapters, currentTitle, currentChapterNo, body);
                currentChapterNo = Integer.parseInt(matcher.group(1));
                currentTitle = line.trim();
                body.setLength(0);
            } else {
                body.append(line).append('\n');
            }
        }
        flushChapter(chapters, currentTitle, currentChapterNo, body);

        if (chapters.isEmpty()) {
            String content = rawText.trim();
            if (!content.isEmpty()) {
                chapters.add(new ChapterText(1, 1, "全文", content));
            }
        }
        return chapters;
    }

    /**
     * 从正文前的前言或文件名中提取《书名》。
     */
    public static String extractBookTitle(String fileName, String rawText) {
        String fromText = findTitleInText(rawText);
        if (!fromText.isBlank()) {
            return fromText;
        }
        return findTitleInFileName(fileName);
    }

    public static String findTitleInText(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        int sampleEnd = Math.min(rawText.length(), 2000);
        Matcher matcher = Pattern.compile("《([^》]+)》").matcher(rawText.substring(0, sampleEnd));
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return "";
    }

    public static String findTitleInFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "";
        }
        String base = fileName;
        int slash = Math.max(base.lastIndexOf('/'), base.lastIndexOf('\\'));
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        if (base.toLowerCase().endsWith(".txt")) {
            base = base.substring(0, base.length() - 4);
        }
        Matcher matcher = Pattern.compile("《([^》]+)》").matcher(base);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return base.trim();
    }

    private static void flushChapter(List<ChapterText> chapters, String title, int chapterNo, StringBuilder body) {
        if (title == null) {
            return;
        }
        chapters.add(new ChapterText(chapters.size() + 1, chapterNo, title, body.toString().trim()));
    }
}
