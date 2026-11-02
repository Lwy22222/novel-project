package com.booklist.novel.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booklist.novel.entity.UserBookInteraction;

@Mapper
public interface UserBookInteractionMapper extends BaseMapper<UserBookInteraction> {
    
}
