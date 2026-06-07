package com.booklist.novel.controller;


import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.booklist.novel.annotation.NoAuth;
import com.booklist.novel.common.result.Result;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.common.utils.JwtUtil;
import com.booklist.novel.entity.UserInfo;
import com.booklist.novel.model.response.RelationByOwnVO;
import com.booklist.novel.model.response.UserVO;
import com.booklist.novel.service.IUserBookTagService;
import com.booklist.novel.service.IUserService;

import lombok.AllArgsConstructor;

import java.util.HashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;



@RestController
@RequestMapping("/users")
@AllArgsConstructor
public class UserController {
    

    private final IUserService userService;
    private final JwtUtil jwtUtil;
    private final IUserBookTagService userBookTagService;

    @NoAuth
    @PostMapping
    public Result register(@RequestBody UserInfo user) {
        
        UserVO userInfo = userService.register(user.getNickName(), user.getPassword());
        
        if (userInfo == null){
            return Result.error(ResultCode.REGISTER_ERROR);
        }
        String token = jwtUtil.createToken(userInfo.id());

        Map<String,Object> claims = new HashMap<>();
        claims.put("token", token);
        claims.put("userInfo",userInfo);

        return Result.success(claims);
    }
    
    @NoAuth
    @PostMapping("/login")
    public Result login(@RequestBody UserInfo user) {
        
        UserVO resUser = userService.login(user.getUserName(), user.getPassword());

        if (resUser == null){
            return Result.error(ResultCode.LOGIN_ERROR);
        }
        String token = jwtUtil.createToken(resUser.id());

        Map<String,Object> claims = new HashMap<>();

        claims.put("token",token);
        claims.put("userInfo",resUser);

        return Result.success(claims);
    }
    
    @GetMapping("/{id}/book_tag")
    public Result usersOwnRelation(
        @RequestParam(defaultValue = "1") int current,
        @RequestParam(defaultValue = "5") int size,
        @PathVariable("id") Long userId) {
        
        System.out.println("UserId"+userId);
        IPage<RelationByOwnVO> relationIpage = userBookTagService.showOwnRelation(current, size, userId);

        
        if (relationIpage == null)
            {
                Result.error(ResultCode.NOT_RESLUT);
            }
        return Result.success(relationIpage);
    }
    
}
