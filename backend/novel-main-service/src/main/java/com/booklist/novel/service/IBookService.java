package com.booklist.novel.service;

import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.model.request.BookDOT;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookVO;

public interface IBookService extends IService<BookInfo>{

    // 注册书籍
    // public int registerBook(String title,String author);

    public int registerBook(BookDOT book);

    // 编辑书籍
    public int editeBook(Long id,BookDOT book);

    // 删除书籍
    public int deleteBook(Long id);

    //按页查询
    public Page<BookListVO> getBookPage(int page,int size,String title,String author);

    //书籍详情
    public BookVO getBookDetail(Long id);

    //书籍上传
    public BookVO uploadBook(MultipartFile file);


    



    
} 
