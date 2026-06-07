package com.booklist.novel.service.impl;

import java.util.Collections;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.mapper.BookMapper;
import com.booklist.novel.model.request.BookDOT;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookVO;
import com.booklist.novel.service.IBookService;


/*
    @Function: 图书功能，添加图书、删除图书、根据title来查找图书、
 */
@Service
public class BookServiceImpl 
            extends ServiceImpl<BookMapper,BookInfo>
            implements IBookService{

    @Autowired
    BookMapper bookMapper;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    // 定义 Redis 中存放点击量的 Key 前缀
    private static final String BOOK_CLICK_KEY_PREFIX = "book:clicks:";
    

    @Override
    public int registerBook(String title,String author){

        
        LambdaQueryWrapper<BookInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BookInfo::getTitle, title)
                .eq(BookInfo::getAuthor, author);

        // 使用selectCount 性能更好
        Long count = bookMapper.selectCount(wrapper);

        Long currentUserId = BaseContext.getCurrentId();

        if (count > 0){

            throw new BussinessException(ResultCode.REPEAT_BOOK);
        }

        BookInfo newBook  = new BookInfo();
        newBook.setAuthor(author);
        newBook.setTitle(title);
        newBook.setUploader(currentUserId);

        return bookMapper.insert(newBook);
        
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
    public int deleteBook(Long id,BookDOT book){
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
    public BookVO getBookdetail(Long id){
        BookInfo book = bookMapper.selectById(id);
        Long userId = BaseContext.getCurrentId();
        Integer finalClicks;
        if (book == null){
            throw new BussinessException(ResultCode.BOOK_NOT_EXIST);
        }
        String key = BOOK_CLICK_KEY_PREFIX+id;
        if (userId != null){

            // 1. 【核心修复】检查 Redis 里有没有这个键
            if (!redisTemplate.hasKey(key)) {
                // 如果没有，说明是冷数据，去 MySQL 捞出历史点击量（假设你的表里字段叫 getClickCount）
                Integer historyClicks = book.getViewCount() != 0 ? book.getViewCount() : 0;
                // 塞进 Redis 充当初始值
                redisTemplate.opsForValue().set(key, historyClicks);
            }
            
            Long currentCount = redisTemplate.opsForValue().increment(key);
            finalClicks = currentCount.intValue();
        }else{
            // ⚪ 情况 B：未登录游客，只允许“白嫖”查看，绝不触发 increment 自增！
        
            // 我们尝试去 Redis 捞一下当前最新的点击量
            Object redisValue = redisTemplate.opsForValue().get(key);
            
            if (redisValue != null) {
                // 如果 Redis 里有（热数据），直接用 Redis 里的最新值返回给游客看
                finalClicks = ((Number) redisValue).intValue();
            } else {
                // 如果 Redis 里连这个 Key 都没有（冷数据），直接用 MySQL 里的历史值返回
                finalClicks = book.getViewCount() != null ? book.getViewCount() : 0;
            }
        }

        return new BookVO(book.getId(),
        book.getTitle(),
        book.getCoverUrl(),
        book.getAuthor(),
        book.getFinishStatue(),
        book.getDescription(),
        book.getSourceUrl(),
        book.getAvgScore(),
        finalClicks,
        book.getRatingCount(),
        book.getRecommendCount());
        
    }

    

    @Override
    public Integer getClickCount(Long bookId) {
        String key = BOOK_CLICK_KEY_PREFIX + bookId;
        Integer clicks = (Integer) redisTemplate.opsForValue().get(key);
        return clicks != null ? clicks : 0;
    }
    



    




    

    

}
