package com.booklist.novel.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.ExampleMatcher.MatchMode;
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
        // 初始化 MyBatis-Plus 的 Page 对象
        Page<BookInfo> bookInfoPage = new Page<>(page, size);
        
        if (searchCondition.getMatchMode() == MatchMode.ALL ) {
            // 这里如果分布查询可能查询出大量的数据 可能回导致内存溢出的风险，因此采用子查询的方式
            searchMapper.selectPageByTagsALL(bookInfoPage,searchCondition.getIncludeTagIds(),searchCondition.getExcludeTagIds());
        }else{
            searchMapper.selectPageByTagsANY(bookInfoPage,searchCondition.getIncludeTagIds(),searchCondition.getExcludeTagIds());
        }
        

        // 拿到当前页的的数据（只针对当前页进行后续操作，性能拉满）
        List<BookInfo> currentPageBooks = bookInfoPage.getRecords();
        if (CollectionUtils.isEmpty(currentPageBooks)) {
            return new Page<>(page, size);
        }

        // 拿到当前页的书本 ID，去批量查它们的标签名
        List<Long> currentPageBookIds = currentPageBooks.stream().map(BookInfo::getId).toList();
        List<BookTagNameVO> tagList = searchMapper.selectBatchBooksTagName(currentPageBookIds);

        // 分组
        Map<Long, List<String>> bookTagMap = tagList.stream()
            .collect(Collectors.groupingBy(
                BookTagNameVO::getBookId,
                Collectors.mapping(BookTagNameVO::getTagName, Collectors.toList())
            ));

        // 拼装结果 Records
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

        // 把组装好的 records 塞进一个新的 Page<BookListVO> 返回给前端
        Page<BookListVO> resultPage = new Page<>(page, size);
        resultPage.setRecords(records);
        resultPage.setTotal(bookInfoPage.getTotal()); // 把总条数原封不动地传给前端
        
        return resultPage;
    }
    
}
