package com.booklist.novel.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.booklist.novel.entity.UserInfo;
import com.booklist.novel.model.response.UserVO;

public interface IUserService extends IService<UserInfo> {

    public UserVO register(String nickName,String password);


    public UserVO login(String userName,String password);
}
