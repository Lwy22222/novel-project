package com.booklist.novel.component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class ClickBufferService {
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    private final ConcurrentHashMap<Long, LongAdder> localClickBuffer = new ConcurrentHashMap<>();

    public void addClick(Long bookId) {
        LongAdder counter = localClickBuffer.computeIfAbsent(bookId, k -> new LongAdder());
        counter.increment();

        // 攒够 10 次，异步或者批量同步到 Redis
        if (counter.sum() >= 10) {
            synchronized (counter) {
                if (counter.sum() >= 10) {
                    long count = counter.sumThenReset();
                    redisTemplate.opsForValue().increment("book:clicks:" + bookId, count);
                }
            }
        }
    }

    public int getRealTimeClicks(Long bookId, Integer mysqlCount) {
        Object redisVal = redisTemplate.opsForValue().get("book:clicks:" + bookId);
        long pending = localClickBuffer.containsKey(bookId) ? localClickBuffer.get(bookId).sum() : 0;
        
        if (redisVal != null) {
            return ((Number) redisVal).intValue() + (int) pending;
        }
        
        int base = mysqlCount != null ? mysqlCount : 0;
        redisTemplate.opsForValue().set("book:clicks:" + bookId, base);
        return base;
    }

    
}
