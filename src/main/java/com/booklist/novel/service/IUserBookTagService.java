package com.booklist.novel.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.booklist.novel.entity.UserBookTagRelation;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookTagVO;
import com.booklist.novel.model.response.RelationByOwnVO;

public interface IUserBookTagService extends IService<UserBookTagRelation> {
    
    // 添加书的标签
    public boolean addTagToBook(Long bookId, Long tagId);


    // 搜索一个标签对应的好多书的列表
    public IPage<BookListVO> OneTagMuiltBook(int current,int size,Long tagId);

    // 得到一本书对应的多个标签
    public List<BookTagVO> OneBookDetailTag(Long bookId);

    // 删除对应的书和标签关系
    public boolean deleteRelation(Long id);

    // 编辑
    public boolean editRelation(Long id,UserBookTagRelation relation);

    // 个人打标签的情况
    public Page<RelationByOwnVO> showOwnRelation(int current, int size, Long clientId);

    
    public void bindTagsToBook(Long bookId, List<String> inputTagNames);

} 