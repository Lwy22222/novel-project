package com.booklist.novel.service.impl;


import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;


import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.booklist.common.dto.BookMetaDTO;
import com.booklist.common.feign.IAiBookClient;
import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.constant.RedisKeyConstants;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.mapper.BookMapper;
import com.booklist.novel.mapper.UserBookTagMapper;
import com.booklist.novel.model.request.BookDOT;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookVO;
import com.booklist.novel.model.response.BookTagVO;
import com.booklist.novel.service.IBookService;
import com.booklist.novel.service.IUserBookTagService;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;





/*
    @Function: 图书功能，添加图书、删除图书、根据title来查找图书、
 */
@Service
@Slf4j
@AllArgsConstructor
public class BookServiceImpl 
            extends ServiceImpl<BookMapper,BookInfo>
            implements IBookService{

    // private final BookTagVO bookTagVO;


    private final BookMapper bookMapper;


    private final RedisTemplate<String, Object> redisTemplate;


    private final UserBookTagMapper userBookTagMapper;
    

    private final StringRedisTemplate stringRedisTemplate;


    private final IUserBookTagService userBookTagService;

    private final IAiBookClient aiClient;


    private static final long MAX_SIZE = 10 * 1024 * 1024L; // 限制 10MB


    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int registerBook(BookDOT book){

    // 1. 检查重复图书
        LambdaQueryWrapper<BookInfo> wrapper = new LambdaQueryWrapper<BookInfo>()
                .eq(BookInfo::getTitle, book.title())
                .eq(BookInfo::getAuthor, book.author());

        if (bookMapper.selectCount(wrapper) > 0) {
            throw new BussinessException(ResultCode.REPEAT_BOOK);
        }

        Long currentUserId = BaseContext.getCurrentId();
        if(currentUserId == null || currentUserId<0){
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }

        // 2. 构造图书实体
        BookInfo newBook = new BookInfo();
        newBook.setAuthor(book.author());
        newBook.setTitle(book.title());
        newBook.setUploader(currentUserId);
        newBook.setDescription(book.description());
        newBook.setCoverUrl(book.coverUrl());
        newBook.setFinishStatue(book.finishStatue());

        // 3. 插入图书主表
        if (bookMapper.insert(newBook) <= 0) {
            throw new BussinessException(ResultCode.BOOK_ADD_FAILED);
        }

        // 4. 绑定标签（内部处理了非空）
        userBookTagService.bindTagsToBook(newBook.getId(), book.tags());

        return 1;
    }

    @Override
    public int editeBook(Long id,BookDOT book){
        Long userId = BaseContext.getCurrentId();
        
        BookInfo oldBook = bookMapper.selectById(id);
        if (oldBook == null){
            throw new BussinessException(ResultCode.BOOK_NOT_EXIST);
        }

        if (!userId.equals(oldBook.getUploader())){
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }
        BookInfo bookupdate = new BookInfo();

        bookupdate.setId(id);
        bookupdate.setTitle(book.title());
        bookupdate.setAuthor(book.author());
        bookupdate.setCoverUrl(book.coverUrl());
        bookupdate.setFinishStatue(book.finishStatue());
        bookupdate.setDescription(book.description());

        int res  = bookMapper.updateById(bookupdate);
        if (res <= 0){
            throw new BussinessException(ResultCode.UPDATE_FILED);
        }

        return res;
    }

    @Override
    public int deleteBook(Long id){
        Long userId = BaseContext.getCurrentId();
        BookInfo findedBook =bookMapper.selectById(id);
        if (findedBook == null){
            throw new BussinessException(ResultCode.BOOK_NOT_EXIST);
        }
        if (!userId.equals(findedBook.getUploader())){
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }
        // 这第一种写法
        LambdaUpdateWrapper<BookInfo> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(BookInfo::getId, id)
                .set(BookInfo::getStatus,0);
        return bookMapper.update(null,wrapper);

        // 第二种
        // return new LambdaUpdateChainWrapper<>(bookMapper)
        // .eq(BookInfo::getId, book.id())
        // .set(BookInfo::getStatus, 0)
        // .update(); // 这个 .update() 会自动帮你调用 mapper 执行

        //第三种，由于加上了 @TableLogic(value = "1",delval = "0")
        // return bookMapper.deleteById(book.id());   
    }


    @Override
    public Page<BookListVO> getBookPage(int page,int size,String title,String author){
        // 1. 创建分页对象
        Page<BookInfo> pageInfo = new Page<>(page, size);
    
        // 2. 构造查询条件
        LambdaQueryWrapper<BookInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(title != null, BookInfo::getTitle, title)
                .like(author != null, BookInfo::getAuthor,author)
            .orderByAsc(BookInfo::getUpdateTime); // 按时间倒序
           
        // 3. 执行查询
        bookMapper.selectPage(pageInfo, wrapper);

        return (Page<BookListVO>) pageInfo.convert(entity->{
            return new BookListVO(
                entity.getId(),
                entity.getTitle(),
                entity.getAuthor(),
                entity.getCoverUrl(),
                entity.getDescription(),
                Collections.emptyList()
            );
        });
    }

    @Override
    public BookVO getBookDetail(Long id) {
        // 1. 获取书籍信息（处理缓存穿透）
        BookInfo book = getBookFromCacheOrDB(id);
        if (book == null) {
            throw new BussinessException(ResultCode.BOOK_NOT_EXIST);
        }

        // 2. 处理点击量逻辑
        Integer finalClicks = handleViewCount(book);

        // 3.这里add the tag of book
        List<BookTagVO> booktag = getBookTagFromCacheOrDB(id);


        // 3. 封装并返回 VO
        return convertToBookVO(book, finalClicks,booktag);
    }

    /**
     * 1. 查找书籍：Redis -> MySQL -> 缓存空对象(穿透保护)
     */
    private BookInfo getBookFromCacheOrDB(Long id) {
        String bookKey = RedisKeyConstants.buildBookInfoCacheKey(id);
        // 尝试获取
        Object cachedBook = redisTemplate.opsForValue().get(bookKey);
        if (cachedBook != null) {
            // 如果是特殊标记的空对象(如字符串"NULL")，说明确实不存在
            if ("NULL".equals(cachedBook.toString())) return null;
            return (BookInfo) cachedBook;
        }

        // 缓存没有，查库
        BookInfo book = bookMapper.getdeteleBookInfo(id);
        if (book != null) {
            redisTemplate.opsForValue().set(bookKey, book, Duration.ofMinutes(30));
        } else {
            // 缓存穿透保护：存一个标识符，过期时间短一点
            redisTemplate.opsForValue().set(bookKey, "NULL", Duration.ofMinutes(5));
        }
        return book;
    }

    
    /**
     * 2. 处理点击量逻辑：自增或获取 
     */
    private Integer handleViewCount(BookInfo bookInfo) {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            log.warn("当前访问者无身份标识，跳过计数");
            return bookInfo.getViewCount(); // 如果没获取到身份，直接返回 MySQL 原本的数字做兜底
        }

        String totalViewKey = RedisKeyConstants.buildBookClickKey(bookInfo.getId());
        String uvSetKey = RedisKeyConstants.buildBookUvSetKey(bookInfo.getId());

        // 1. 往当天花名册打卡
        Long isNewView = stringRedisTemplate.opsForSet().add(uvSetKey, String.valueOf(userId));
        stringRedisTemplate.expire(uvSetKey, 24, TimeUnit.HOURS);

        // 2. 判断是否是今日首次访问
        if (isNewView == 1) {
            // 检查显示屏 Key 在 Redis 里存不存在
            Boolean isExistKey = stringRedisTemplate.hasKey(totalViewKey);
            
            if (Boolean.TRUE.equals(isExistKey)) {
                // 【情况 A】：Redis 里面有数字，正常执行分布式自增 +1
                stringRedisTemplate.opsForValue().increment(totalViewKey);
                log.info("【书籍点击】Redis 计数器正常自增 +1");
            } else {
                // 【情况 B】：Redis 里没数字（冷启动），从 bookInfo 捞出老底
                // 💡 健壮性防空指针：防止数据库里的 viewCount 是 null
                int baseCount = bookInfo.getViewCount() != null ? bookInfo.getViewCount() : 0;
                
                // 老底加上本次点击，就是初始化的值
                int initViewCount = baseCount + 1;
                stringRedisTemplate.opsForValue().set(totalViewKey, String.valueOf(initViewCount));
                log.info("【冷启动同步】Redis无计数，从MySQL同步老底并初始化为: {}", initViewCount);
            }
        } else {
            log.info("【点击去重】该身份(ID: {})今天已经看过了，不加计数", userId);
        }

        // 3. 最终返回：从 Redis 拿热乎的最新的总数字
        String finalCountStr = stringRedisTemplate.opsForValue().get(totalViewKey);
        return finalCountStr != null ? Integer.valueOf(finalCountStr) : bookInfo.getViewCount();
    }


    /**
     * 与其等用户把 10MB 传完到 8080 再算 Hash 发现重复，不如在 8080 多开一个极轻量的 GET /api/books/check-hash?hash=xxx 接口。前端选完文件后，用浏览器自带的 crypto.subtle 算好 SHA-256（10MB 只需约 20 毫秒），先发这 64 个字符问一下 8080：如果 Redis 里已经有了，直接绑定记录并返回成功，连 10MB 的网络上传都直接省掉。
     */
    public BookVO uploadBook(MultipartFile file){
        Long userId = BaseContext.getCurrentId();
        if(userId== null || userId <= 0){
            throw new BussinessException(ResultCode.UNAUTHORIZED);
        }

        if(file.getSize() > MAX_SIZE){
            throw new BussinessException(ResultCode.FILE_TO_LARGE);
        }
        
        String originalFilename = file.getOriginalFilename();
        if(originalFilename == null || !originalFilename.toLowerCase().endsWith(".txt")){
            throw new BussinessException(ResultCode.FILE_TYPE_ERROR);
        }

        try {
            String hashcode = DigestUtils.md5DigestAsHex(file.getInputStream());
            String fileKey = RedisKeyConstants.buildHashKeyFile(hashcode);
            Boolean isNew = redisTemplate.opsForValue().setIfAbsent(fileKey,hashcode, Duration.ofDays(7));
            if(!Boolean.TRUE.equals(isNew)){
                throw new BussinessException(ResultCode.FILE_DUPLICATE);
            }

            BookInfo newBook = new BookInfo();
            newBook.setAuthor("not known");
            newBook.setTitle(originalFilename);
            newBook.setUploader(userId);
            if(bookMapper.insert(newBook) < 0){
                throw new BussinessException(ResultCode.BOOK_ADD_FAILED);
            }

            BookMetaDTO book = aiClient.generateFile(newBook.getId(), file);
            if (book == null) {
                throw new BussinessException(ResultCode.BOOK_ADD_FAILED);
            }
            this.editeBook(newBook.getId(), new BookDOT(
                    book.getTitle(),
                    book.getAuthor(),
                    null,
                    book.getDescription(),
                    null,
                    book.getFinishStatue(),
                    book.getTags()));

            BookInfo savedBook = bookMapper.selectById(newBook.getId());
            if (savedBook == null) {
                throw new BussinessException(ResultCode.BOOK_NOT_EXIST);
            }
            return convertToBookVO(
                    savedBook,
                    savedBook.getViewCount(),
                    getBookTagFromCacheOrDB(savedBook.getId()));

        } catch (IOException e) {
            log.error("上传文件读取失败", e);
            throw new BussinessException(ResultCode.FILE_NULL);
        }
    }

    private List<BookTagVO> getBookTagFromCacheOrDB(Long id){
        String bookKey = RedisKeyConstants.buildOneBookTagKey(id);
        // 尝试获取
        Object cacheTag = redisTemplate.opsForValue().get(bookKey);
        if (cacheTag != null) {
            // 如果是特殊标记的空对象(如字符串"NULL")，说明确实不存在
            if ("NULL".equals(cacheTag.toString())) return null;
            return (List<BookTagVO>) cacheTag;
        }

        // 缓存没有，查库
        List<BookTagVO> tag = userBookTagMapper.selectTagsByBookId(id);
        if (tag != null) {
            redisTemplate.opsForValue().set(bookKey, tag, Duration.ofMinutes(30));
        } else {
            // 缓存穿透保护：存一个标识符，过期时间短一点
            redisTemplate.opsForValue().set(bookKey, "NULL", Duration.ofMinutes(5));
        }
        return tag;

    }
    /**
     * 3. 格式转换
     */
    private BookVO convertToBookVO(BookInfo book, Integer clicks,List<BookTagVO> booktag) {
        return new BookVO(
            book.getId(), book.getTitle(), book.getCoverUrl(), book.getAuthor(),
            book.getFinishStatue(), book.getDescription(), book.getSourceUrl(),
            book.getAvgScore(), clicks, book.getRatingCount(), book.getRecommendCount(),
            booktag
        );
    }




    




    

    

}
