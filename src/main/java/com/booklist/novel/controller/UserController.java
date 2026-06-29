package com.booklist.novel.controller;


import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.booklist.novel.annotation.NoAuth;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.Result;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.common.utils.JwtUtil;
import com.booklist.novel.constant.RedisKeyConstants;
import com.booklist.novel.entity.UserInfo;
import com.booklist.novel.model.response.RelationByOwnVO;
import com.booklist.novel.model.response.UserVO;
import com.booklist.novel.service.IUserBookTagService;
import com.booklist.novel.service.IUserService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.AllArgsConstructor;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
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
    private final StringRedisTemplate stringRedisTemplate;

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

    @PostMapping("/logout")
    public Result logout(HttpServletRequest request) {
       // 1. 从 Header 中提取 Token
        String token = request.getHeader("Authorization");
        
        // 工业级防御：如果前端根本没传 Token，直接当做成功返回（因为本来就已经是无登录状态了）
        if (token == null || token.trim().isEmpty()) {
            return Result.success(null);
        }

        // 2. 计算这个 Token 具体的残余寿命
        long remainingSeconds = jwtUtil.getRemainingTimeInSeconds(token);

        // 防止发生缓存雪崩的现象
        remainingSeconds = jwtUtil.getRemainingTimeInSeconds(token);

        // 3. 执行清理和拉黑操作
        if (remainingSeconds > 0) {
            // 🚀 【工业级黑名单】：将其打入冷宫，寿命等于它残余的秒数，多一秒都不浪费内存
            String blacklistKey = RedisKeyConstants.buildLimitWindowKey(token);
            stringRedisTemplate.opsForValue().set(blacklistKey, "1", remainingSeconds, TimeUnit.SECONDS);
        }

        try {
            // 🚀 【多端清理】：把多端登录限制的 Redis 存根也一并拔掉
            Long userId = jwtUtil.parseToken(token);
            String activeKey = RedisKeyConstants.buildAuthActiveUserKey(userId);
            stringRedisTemplate.delete(activeKey);
        } catch (Exception e) {
            // 如果解析用户 ID 失败（比如传了个瞎编的伪造 Token 来恶意刷注销接口）
            // 没关系，直接吃掉异常，保证接口不崩溃，保护系统
            return null;
        }

        return Result.success("成功退出");
    }
    
    @GetMapping("/{id}/book_tag")
    public Result usersOwnRelation(
        @RequestParam(defaultValue = "1") int current,
        @RequestParam(defaultValue = "5") int size,
        @PathVariable("id") Long userId) {
        
        IPage<RelationByOwnVO> relationIpage = userBookTagService.showOwnRelation(current, size, userId);

        
        if (relationIpage == null)
            {
                Result.error(ResultCode.NOT_RESLUT);
            }
        return Result.success(relationIpage);
    }
    
}
