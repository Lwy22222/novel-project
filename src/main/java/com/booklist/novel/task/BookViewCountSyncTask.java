package com.booklist.novel.task;



import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.booklist.novel.constant.RedisKeyConstants;
import com.booklist.novel.mapper.BookMapper;

import lombok.extern.slf4j.Slf4j;

import java.util.Set;

@Slf4j
@Component
public class BookViewCountSyncTask {

    // 💡 1. 强制统一使用纯文本专家，拒绝乱码与类型转换异常
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    
    @Autowired
    private BookMapper bookMapper;

    /**
     * 每隔 10 分钟执行一次同步
     */
    @Scheduled(cron = "0 0/10 * * * ?")
    public void syncClickCountToMysql() {
        // 💡 2. 使用中央常量 Key，彻底杜绝手写字符串对不上的 Bug
        String scanPattern = RedisKeyConstants.BOOK_CLICK_COUNT_PREFIX + "*";
        Set<String> keys = stringRedisTemplate.keys(scanPattern);
        
        if (keys == null || keys.isEmpty()) {
            return; // 没人点击，直接收工，保护 MySQL
        }

        log.info("【定时任务】发现有热度变动，开始同步点击量至 MySQL...");

        for (String key : keys) {
            try {
                // 3. 从 "book:viewCount:1001" 中精准切出 "1001"
                String idStr = key.substring(RedisKeyConstants.BOOK_CLICK_COUNT_PREFIX.length());
                Long bookId = Long.parseLong(idStr);

                // 4. 用 String 接收，安全转化
                String clicksStr = stringRedisTemplate.opsForValue().get(key);
                if (clicksStr != null) {
                    Integer clicks = Integer.valueOf(clicksStr);

                    // 5. 更新进 MySQL
                    bookMapper.updateViewCount(bookId, clicks);
                    log.info("【定时任务落盘】书籍 ID: {} -> 最新点击量 {} 已同步", bookId, clicks);
                }
            } catch (Exception e) {
                // 💡 6. 还记得刚学的吗？高并发任务必须加 try-catch 保护，防止某一个 key 解析报错导致整个定时任务崩溃
                log.error("【定时任务异常】同步 Key [{}] 时发生错误: ", key, e);
            }
        }
        log.info("====== [定时任务] 本轮点击量同步全线完成 ======");
    }
    

}
