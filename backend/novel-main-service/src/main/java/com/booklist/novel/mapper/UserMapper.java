package com.booklist.novel.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.booklist.novel.entity.UserInfo;


@Mapper
public interface UserMapper extends BaseMapper<UserInfo> {
    
}
