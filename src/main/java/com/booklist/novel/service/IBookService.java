package com.booklist.novel.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.model.request.BookDOT;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookVO;

public interface IBookService extends IService<BookInfo>{

    // 注册书籍
    public int registerBook(String title,String author);

    // 编辑书籍
    public int editeBook(Long id,BookDOT book);

    // 删除书籍
    public int deleteBook(Long id,BookDOT book);

    //按页查询
    public Page<BookListVO> getBookPage(int page,int size,String title,String author);

    //书籍详情
    public BookVO getBookdetail(Long id);

    //获取书籍的点击量
    public Integer getClickCount(Long bookId);

    



    
} 
