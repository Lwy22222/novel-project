package com.booklist.novel.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collector;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.mapper.BookMapper;
import com.booklist.novel.mapper.SearchMapper;
import com.booklist.novel.model.request.SearchAdvanceDTO;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookTagNameVO;
import com.booklist.novel.service.ISearchAdvanceService;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class SearchAdvanceServiceImpl 
            extends ServiceImpl<SearchMapper,BookInfo>
            implements ISearchAdvanceService{

    private final SearchMapper searchMapper;
    private final BookMapper bookMapper;
    @Override
    public Page<BookListVO> advanceSerBookTag(SearchAdvanceDTO searchCondition, int page, int size) {
        // 1. 依然是先通过标签，捞出所有符合条件的小说 ID 集合（全量，不在这里分页）
        List<Long> bookIds = searchMapper.selectBookIdsByTagIds(
            searchCondition.getIncludeTagIds(),
            searchCondition.getIncludeTagIds().size(),
            searchCondition.getExcludeTagIds()
        );

        // 防御：如果一个符合条件的 ID 都没有，直接返回一个空的分页对象
        if (CollectionUtils.isEmpty(bookIds)) {
            return new Page<>(page, size);
        }

        // 2. ✨【在这里用上分页！】初始化 MyBatis-Plus 的 Page 对象
        Page<BookInfo> bookInfoPage = new Page<>(page, size);
        
        // 3. ✨【关键重构】：用 selectPage 代替 selectBatchIds！
        // 这样，MyBatis-Plus 就会自动帮你在 SQL 尾部拼上 LIMIT x, y，从而只查出当前页的 10 条或 20 条数据
        LambdaQueryWrapper<BookInfo> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(BookInfo::getId, bookIds)
                    .orderByDesc(BookInfo::getId); // 你甚至可以在这里顺便加上你的排序规则
                    
        bookMapper.selectPage(bookInfoPage, queryWrapper);

        // 4. 拿到当前页的【这 20 本书】的数据（只针对当前页进行后续操作，性能拉满）
        List<BookInfo> currentPageBooks = bookInfoPage.getRecords();
        if (CollectionUtils.isEmpty(currentPageBooks)) {
            return new Page<>(page, size);
        }

        // 5. 拿到当前页的 20 个书本 ID，去批量查它们的标签名（只查 20 本，而不是查全量，性能极高！）
        List<Long> currentPageBookIds = currentPageBooks.stream().map(BookInfo::getId).toList();
        List<BookTagNameVO> tagList = searchMapper.selectBatchBooksTagName(currentPageBookIds);

        // 6. 分组
        Map<Long, List<String>> bookTagMap = tagList.stream()
            .collect(Collectors.groupingBy(
                BookTagNameVO::getBookId,
                Collectors.mapping(BookTagNameVO::getTagName, Collectors.toList())
            ));

        // 7. 拼装结果 Records
        List<BookListVO> records = new ArrayList<>();
        for (BookInfo book : currentPageBooks) {
            BookListVO vo = new BookListVO(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getDescription(),
                book.getCoverUrl(),
                // 建议改用 getOrDefault，防止没有标签的小说报空指针异常
                bookTagMap.getOrDefault(book.getId(), Collections.emptyList()) 
            );
            records.add(vo);
        }

        // 8. ✨【最后完美返回】：把组装好的 records 塞进一个新的 Page<BookListVO> 返回给前端
        Page<BookListVO> resultPage = new Page<>(page, size);
        resultPage.setRecords(records);
        resultPage.setTotal(bookInfoPage.getTotal()); // 把总条数原封不动地传给前端
        
        return resultPage;
    }
    
}
