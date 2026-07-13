package com.booklist.novel.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.model.request.SearchAdvanceDTO;
import com.booklist.novel.model.response.BookListVO;

public interface ISearchAdvanceService extends IService<BookInfo> {
    public Page<BookListVO> advanceSerBookTag(SearchAdvanceDTO searchCondition,int page,int size);
}
