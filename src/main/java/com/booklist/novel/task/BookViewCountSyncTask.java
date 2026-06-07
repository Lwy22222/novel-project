package com.booklist.novel.task;



import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.booklist.novel.mapper.BookMapper;

import java.util.Set;

@Component // 让 Spring 能够扫描并管理这个类
public class BookViewCountSyncTask {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    @Autowired
    private BookMapper bookMapper;

    // 保持和 Service 里的前缀完全一致
    private static final String BOOK_CLICK_KEY_PREFIX = "book:clicks:";

    /**
     * 每隔 1 分钟执行一次同步 (60000 毫秒)
     * 如果想改时间，直接改这个数字就行（比如 5 分钟就是 300000）
     */
    @Scheduled(fixedRate = 60000)
    public void syncClickCountToMysql() {
        // 1. 扫描 Redis 里所有以 "book:clicks:" 开头的 Key
        Set<String> keys = redisTemplate.keys(BOOK_CLICK_KEY_PREFIX + "*");
        if (keys == null || keys.isEmpty()) {
            return; // 如果 Redis 里没人点击，直接结束，不打扰 MySQL
        }

        for (String key : keys) {
            // 2. 从 Key 中把书籍 ID 抠出来
            // 比如 "book:clicks:1001" 抠出 "1001"
            String idStr = key.substring(BOOK_CLICK_KEY_PREFIX.length());
            Long bookId = Long.parseLong(idStr);

            // 3. 把 Redis 里当前最新的点击量读出来
            Number clicksNum = (Number) redisTemplate.opsForValue().get(key);
            if (clicksNum != null) {
                Integer clicks = clicksNum.intValue();

                // 4. 一把更新进 MySQL 
                // 注意：去你的 BookMapper 里看一下有没有根据 ID 更新点击量的方法
                // 如果没有，可以调用 MyBatis-Plus 的 updateById，或者自己写个简单 SQL
                bookMapper.updateViewCount(bookId, clicks);
            }else{
                System.out.println("失败");;
            }
        }
        System.out.println("====== [定时任务] 已成功将 Redis 点击量同步到 MySQL ======");
    }
}
