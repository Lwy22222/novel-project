package com.booklist.novel.listener;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.booklist.novel.constant.RedisKeyConstants;
import com.booklist.novel.event.InteractionChangedEvent;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
@AllArgsConstructor
public class BookCacheListener {

    
    private final RedisTemplate<String,Object> redisTemplate;

    // 这个注解是精髓：MySQL 成功提交事务后，Spring 会自动异步或同步调用这个方法
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleReviewChanged(InteractionChangedEvent event) {
        String cacheKey = RedisKeyConstants.buildBookInfoCacheKey(event.getBookId());
        redisTemplate.delete(cacheKey);
        // 打印个日志，方便以后排查不一致问题
        log.info("书籍事务提交成功，已成功清除缓存: {}", cacheKey);
    }
}
