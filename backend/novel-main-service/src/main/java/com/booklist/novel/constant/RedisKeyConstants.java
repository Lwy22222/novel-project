package com.booklist.novel.constant;

import java.time.LocalDate;

public class RedisKeyConstants {
    // =========================================================================
    // 1. 静态前缀（常量定义）：专门留给定时任务扫描、批量删除、或者命令行 keys 查找使用
    // =========================================================================
    
    /** 流量防御：滑动窗口限流前缀 */
    public static final String LIMIT_WINDOW_PREFIX = "limit:window:";
    
    /** 核心业务：实时点击量总数计数器前缀 */
    public static final String BOOK_CLICK_COUNT_PREFIX = "book:viewCount:";
    
    /** 核心业务：每日看书去重 Set 账本前缀 */
    public static final String BOOK_UV_SET_PREFIX = "book:uv_set:";
    
    /** 缓存优化：书籍大对象详情缓存前缀 */
    public static final String BOOK_INFO_CACHE_PREFIX = "book:info:";
    
    /** 业务标签：单本书的标签列表前缀 */
    public static final String ONE_BOOK_TAG_PREFIX = "book:tags:";
    
    /** 权限认证：用户激活状态前缀 */
    public static final String AUTH_ACTIVE_USER_PREFIX = "auth:active:user:";
    
    /** 安全防御：JWT Token 封杀黑名单前缀 */
    public static final String AUTH_BLACKLIST_PREFIX = "auth:blacklist:";

    /** 文件hash的前缀 */
    private static final String HASH_KEY_PREFIX = "book:upload:hash:";

    // =========================================================================
    // 2. 动态占位符模板：内部私有，拒绝外部手写 %d 或 %s 拼错
    // =========================================================================
    
    private static final String LIMIT_WINDOW_TEMPLATE = "limit:window:%s";
    private static final String BOOK_CLICK_COUNT_TEMPLATE = "book:viewCount:%d";
    private static final String BOOK_UV_SET_TEMPLATE = "book:uv_set:%d:%s";
    private static final String BOOK_INFO_CACHE_TEMPLATE = "book:info:%d";
    private static final String ONE_BOOK_TAG_TEMPLATE = "book:tags:%d";
    private static final String AUTH_ACTIVE_USER_TEMPLATE = "auth:active:user:%d";
    private static final String AUTH_BLACKLIST_TEMPLATE = "auth:blacklist:%s";
    private static final String HASH_KEY_TEMPLATE = "book:upload:hash:%s";


    // =========================================================================
    // 3. 暴露给全项目调用的静态构建方法（入参强制类型约束，绝不可能拼错）
    // =========================================================================

    /**
     * 构建限流滑动窗口 Key
     * @param ip 用户公网IP地址
     * @return limit:window:127.0.0.1
     */
    public static String buildLimitWindowKey(String ip) {
        return String.format(LIMIT_WINDOW_TEMPLATE, ip);
    }

    /**
     * 构建书籍总点击计数器 Key
     * @param bookId 书籍ID
     * @return book:viewCount:1001
     */
    public static String buildBookClickKey(Long bookId) {
        return String.format(BOOK_CLICK_COUNT_TEMPLATE, bookId);
    }

    /**
     * 构建每日看书去重 Set 账本 Key（自动追加当天日期）
     * @param bookId 书籍ID
     * @return book:uv_set:1001:2026-06-25
     */
    public static String buildBookUvSetKey(Long bookId) {
        String todayStr = LocalDate.now().toString();
        return String.format(BOOK_UV_SET_TEMPLATE, bookId, todayStr);
    }

    /**
     * 构建书籍大对象详情缓存 Key
     * @param bookId 书籍ID
     * @return book:info:1001
     */
    public static String buildBookInfoCacheKey(Long bookId) {
        return String.format(BOOK_INFO_CACHE_TEMPLATE, bookId);
    }

    /**
     * 构建单本书的标签列表缓存 Key
     * @param bookId 书籍ID
     * @return book:tags:1001
     */
    public static String buildOneBookTagKey(Long bookId) {
        return String.format(ONE_BOOK_TAG_TEMPLATE, bookId);
    }

    /**
     * 构建用户激活状态权限 Key
     * @param userId 用户ID
     * @return auth:active:user:8888
     */
    public static String buildAuthActiveUserKey(Long userId) {
        return String.format(AUTH_ACTIVE_USER_TEMPLATE, userId);
    }

    /**
     * 构建 Token 黑名单封杀 Key
     * @param token 已经注销或失效的完整 JWT Token 字符串
     * @return auth:blacklist:eyJhbGciOiJI...
     */
    public static String buildAuthBlacklistKey(String token) {
        return String.format(AUTH_BLACKLIST_TEMPLATE, token);
    }


    /**
     * 构建 hashcode 文件的 Key 
     * @param hashcode 文件对应的hash码
     * @return book:upload:hash:eyJhbGciOiJI...
     */
    public static String buildHashKeyFile(String hashcode) {
        return String.format(HASH_KEY_TEMPLATE, hashcode);
    }

    


}
