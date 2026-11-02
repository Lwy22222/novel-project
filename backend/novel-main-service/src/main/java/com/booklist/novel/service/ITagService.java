package com.booklist.novel.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.booklist.novel.entity.TagInfo;
import com.booklist.novel.model.request.TagDOT;
import com.booklist.novel.model.response.TagVO;

public interface ITagService extends IService<TagInfo>{

    public Boolean addTag(TagInfo tag);

    public Boolean editTag(Long id ,TagDOT tag);

    public Boolean deleteTag(Long tagId);

    public List<TagVO> selectTag(String name);


}
