package com.booklist.novel.common.interceptor;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.constant.RedisKeyConstants;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class RateLimitInterceptor implements HandlerInterceptor{
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    @Value("${rate-limit.enabled:true}")
    private boolean enabled;
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        if (!enabled) {
            return true;
        }

        // 1. 获取用户的真实 IP 地址
        String ip = request.getRemoteAddr();
        String redisKey = RedisKeyConstants.buildLimitWindowKey(ip);

        long currentTime = System.currentTimeMillis(); // 当前时间的毫秒数
        long windowTime = 1000; // 窗口时间 1 秒 (1000毫秒)

        String member = String.valueOf(currentTime) + UUID.randomUUID().toString().substring(0,8);
        // 把当前这次请求的时间戳作为“成员”和“分数”记录到 ZSet 柜子里
        redisTemplate.opsForZSet().add(redisKey, member, currentTime);

        //【核心：移除窗口外的数据】删除当前时间 1 秒前所有的老请求记录
        redisTemplate.opsForZSet().removeRangeByScore(redisKey, 0, currentTime - windowTime);

        //【核心：统计当前窗口内的总数】数数最近这 1 秒内，一共进来了几次
        Long count = redisTemplate.opsForZSet().zCard(redisKey);

       // 整个 ZSet 设个稍微长一点的过期时间（比如20秒），防止冷用户残留垃圾数据
        redisTemplate.expire(redisKey, 20, TimeUnit.SECONDS);

        // 判断是否超过限制
        if (count != null && count >= 3) {
            throw new BussinessException(ResultCode.TOO_MANY_REQUESTS);
        }

        return true;    
    }
}
