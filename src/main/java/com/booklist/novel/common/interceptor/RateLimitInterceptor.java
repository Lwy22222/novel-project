package com.booklist.novel.common.interceptor;

import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class RateLimitInterceptor implements HandlerInterceptor{
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 1. 获取用户的真实 IP 地址
        String ip = request.getRemoteAddr();
        String redisKey = "limit:ip:" + ip;

        // 2. 检查 Redis 里这个 IP 在最近 1 秒内访问了多少次
        // increment 又是你最熟悉的原子自增
        Long count = redisTemplate.opsForValue().increment(redisKey);
        
        if (count == 1) {
            // 如果是第一次访问，设置 1 秒钟后过期失效
            redisTemplate.expire(redisKey, 1, TimeUnit.SECONDS);
        }

        if (count > 3) {
            // 3. 超过 5 次，直接拦截，抛出自定义异常或返回 429 状态码
            throw new BussinessException(ResultCode.TOO_MANY_REQUESTS);
        }

        return true; // 没超过，放行
        
    }
}
@Override
public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    String ip = request.getRemoteAddr();
    String redisKey = "limit:window:" + ip;

    long currentTime = System.currentTimeMillis(); // 当前时间的毫秒数
    long windowTime = 1000; // 窗口时间 1 秒 (1000毫秒)

    // 1. 【核心：移除窗口外的数据】删除当前时间 1 秒前所有的老请求记录
    redisTemplate.opsForZSet().removeRangeByScore(redisKey, 0, currentTime - windowTime);

    // 2. 【核心：统计当前窗口内的总数】数数最近这 1 秒内，一共进来了几次
    Long count = redisTemplate.opsForZSet().zCard(redisKey);

    // 3. 判断是否超过限制
    if (count != null && count >= 3) {
        throw new BussinessException(ResultCode.TOO_MANY_REQUESTS);
    }

    // 4. 没超过限制，把当前这次请求的时间戳作为“成员”和“分数”记录到 ZSet 柜子里
    redisTemplate.opsForZSet().add(redisKey, String.valueOf(currentTime), currentTime);
    
    // 5. 顺手给整个 ZSet 设个稍微长一点的过期时间（比如20秒），防止冷用户残留垃圾数据
    redisTemplate.expire(redisKey, 20, TimeUnit.SECONDS);

    return true;
}