package com.booklist.novel.service.impl;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.booklist.novel.common.exception.BussinessException;

import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.UserInfo;
import com.booklist.novel.mapper.UserMapper;
import com.booklist.novel.model.response.UserVO;
import com.booklist.novel.service.IUserService;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class UserServiceImpl
            extends ServiceImpl<UserMapper,UserInfo>
            implements IUserService {


    private final BCryptPasswordEncoder passwordEncoder;

    @Autowired
    UserMapper userMapper;

    UserServiceImpl(BCryptPasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 注册功能模块:将用户的昵称加上ID来作为登录用户名
     * @param nickName string 
     * @param password string
     * @return UserInfo 创建该用户的信息
     */
    @Override
    public UserVO register(String nickName,String password){

        //密码编码
        String encodePassword = passwordEncoder.encode(password);
        UserInfo user = new UserInfo();
        user.setUserName("PENDING_" + UUID.randomUUID().toString().substring(0, 8));
        user.setNickName(nickName);
        user.setPassword(encodePassword);
        // 插入新的数据 
        /*
        当你执行 userMapper.insert(user) 时，MyBatis-Plus 会完成以下三步：
            1.发送 SQL 到 MySQL。
            2.MySQL 生成自增 ID。
            3.MyBatis-Plus 获取这个 ID，并偷偷调用 user.setId(新ID)。
         */ 
        int res  = userMapper.insert(user);
        if (res <=  0){
            throw new BussinessException(ResultCode.REGISTER_ERROR);
        }

        String userName = nickName + String.valueOf(user.getId());

        user.setUserName(userName);

        res = userMapper.updateById(user); 

        if (res > 0){
            return new UserVO(
                                    user.getId(),
                                    user.getUserName(),
                                    user.getNickName(),
                                    user.getAvatarUrl(),
                                    user.getDescription()
                                );
        }

        throw new BussinessException(ResultCode.REGISTER_ERROR);
        
    }

    /**
     * 用户登录，验证密码是否正确
     * @param userName
     * @param password
     * @return
     */ 

    @Override
    public UserVO login(String userName,String password){
        
        LambdaQueryWrapper<UserInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserInfo::getUserName, userName);

        UserInfo user = userMapper.selectOne(wrapper);
        
        if (user == null){
            log.info("没找到该用户！！！！");
            throw new BussinessException(ResultCode.LOGIN_ERROR);
        }

        boolean password_rs = passwordEncoder.matches(password,user.getPassword());
        
        if (!password_rs){
            log.info("密码没有被正确匹配！！！");
            throw new BussinessException(ResultCode.LOGIN_ERROR);
        }

        return new UserVO( user.getId(),
                                user.getUserName(),
                                user.getNickName(),
                                user.getAvatarUrl(),
                                user.getDescription()
                                );
    }



}


