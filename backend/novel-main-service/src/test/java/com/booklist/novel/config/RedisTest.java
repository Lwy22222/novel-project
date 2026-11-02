package com.booklist.novel.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;

@SpringBootTest
class RedisTest {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Test
    void testConn() {
        // 1. 尝试向 Redis 存入一条数据
        redisTemplate.opsForValue().set("mykey", "VSCode-Success!");
        
        // 2. 尝试取出来
        Object value = redisTemplate.opsForValue().get("mykey");
        
        // 3. 打印结果
        System.out.println("-------------------------");
        System.out.println("Redis中的值是: " + value);
        System.out.println("-------------------------");
    }
}
