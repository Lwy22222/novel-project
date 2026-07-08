package com.booklist.novel.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.entity.UserBookInteraction;
import com.booklist.novel.entity.UserInfo;
import com.booklist.novel.event.InteractionChangedEvent;
import com.booklist.novel.mapper.BookMapper;
import com.booklist.novel.mapper.UserBookInteractionMapper;
import com.booklist.novel.mapper.UserMapper;
import com.booklist.novel.model.request.UserBookInteractionCreateDTO;
import com.booklist.novel.model.request.UserBookInteractionUpdateDTO;
import com.booklist.novel.model.request.converter.UserBookInteractionConverter;
import com.booklist.novel.model.response.UserBookInteractionVO;
import com.booklist.novel.service.IUserBookInteractionService;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@AllArgsConstructor
public class UserBookInteractionServiceImpl
            extends ServiceImpl<UserBookInteractionMapper,UserBookInteraction>
            implements IUserBookInteractionService {

    private final UserMapper userMapper;
    private final UserBookInteractionConverter converter;
    private final UserBookInteractionMapper userBookInteractionMapper;
    private final BookMapper bookMapper;
    private final ApplicationEventPublisher applicationEventpublisher;   

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addInteraction(UserBookInteractionCreateDTO bookinteraction){
        
        Long userId = BaseContext.getCurrentId();

        if(userId == null){
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }

        Long bookId = bookinteraction.getBookId();
        BookInfo book = bookMapper.selectById(bookId);
        if(book == null){
            throw new BussinessException(ResultCode.BOOK_NOT_EXIST);
        }

        // 🔍 增加的防重校验：同一个用户和同一本书只能有一条记录
        LambdaQueryWrapper<UserBookInteraction> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserBookInteraction::getUserId, userId)
                    .eq(UserBookInteraction::getBookId, bookId);
        // 使用 selectCount 性能最好，不需要查出完整字段
        long count = userBookInteractionMapper.selectCount(queryWrapper);
        if (count > 0) {
            // 抛出具体的业务异常，比如 "您已评价过这本书，请勿重复操作"
            throw new BussinessException(ResultCode.INTERACTION_ALREADY_EXIST); 
        }
        UserBookInteraction userBookInteraction = converter.toEntity(bookinteraction);
        userBookInteraction.setUserId(userId);


        int res = userBookInteractionMapper.insert(userBookInteraction);
        if(res<=0){
            throw new BussinessException(ResultCode.INTERACTION_ERROR);
        }

        // 计算差值 (Delta)
        int ratingDelta = 1; // 修改操作，总评价人数永远不会变，差值是 0
        
        // 推荐数的差值 = 新状态(1或0) - 旧状态(1或0)
        // 比如：旧的是 0 (不推荐)，新的是 1 (推荐) -> 1 - 0 = +1 (数据库推荐数加1)
        // 比如：旧的是 1 (推荐)，新的是 0 (不推荐) -> 0 - 1 = -1 (数据库推荐数减1)
        int recommendDelta = bookinteraction.getIsRecommended();

        bookMapper.updateBookStatsAtomic(userBookInteraction.getBookId(), ratingDelta, recommendDelta);

        applicationEventpublisher.publishEvent(new InteractionChangedEvent(bookId));

        return userBookInteraction.getId();

    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateInteraction(UserBookInteractionUpdateDTO userBookInteractionDTO) {
        // 登录校验
        Long currentUserId = BaseContext.getCurrentId();
        if (currentUserId == null || currentUserId < 0) {
            throw new BussinessException(ResultCode.UNAUTHORIZED); // 改为未登录
        }

        UserBookInteraction oldInteraction = userBookInteractionMapper.selectById(userBookInteractionDTO.getId());
        if (oldInteraction == null) {
            throw new BussinessException(ResultCode.INTERACTION_NOT_EXIST); // 找不到这条互动记录
        }

        if(!oldInteraction.getUserId().equals(currentUserId)){
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }
        // 计算差值 (Delta)
        int ratingDelta = 0; // 修改操作，总评价人数永远不会变，差值是 0
        
        // 推荐数的差值 = 新状态(1或0) - 旧状态(1或0)
        // 比如：旧的是 0 (不推荐)，新的是 1 (推荐) -> 1 - 0 = +1 (数据库推荐数加1)
        // 比如：旧的是 1 (推荐)，新的是 0 (不推荐) -> 0 - 1 = -1 (数据库推荐数减1)
        int recommendDelta = userBookInteractionDTO.getIsRecommended() - oldInteraction.getIsRecommended();
        // log.info("推荐{}",recommendDelta);
        
        // 使用 MapStruct 的 MappingTarget 把 DTO 的新值覆盖到旧 Entity 上
        // 这样老字段完好损，新字段成功更新，绝对不会漏掉或清空数据库内容
        converter.updateEntityFromDto(userBookInteractionDTO, oldInteraction);

        // 最终落库
        int res = userBookInteractionMapper.updateById(oldInteraction);
        if (res <= 0) {
            throw new BussinessException(ResultCode.INTERACTION_ERROR);
        }

        
        // 4. 如果推荐状态变了，才去更新 book_info，没变就直接跳过，省一次 SQL 执行！
        if (recommendDelta != 0) {
            bookMapper.updateBookStatsAtomic(oldInteraction.getBookId(), ratingDelta, recommendDelta);
        }

        // 5. 别忘了方案 A 的精髓：发事件去删 Redis 缓存
        applicationEventpublisher.publishEvent(new InteractionChangedEvent(oldInteraction.getBookId()));
        
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteInteraction(Long id) {
        // 1. 登录校验（去掉了 userId < 0）
        Long userId = BaseContext.getCurrentId();
        if (userId == null || userId < 0) {
            throw new BussinessException(ResultCode.UNAUTHORIZED);
        }

        // 2. 查是否存在
        UserBookInteraction interaction = userBookInteractionMapper.selectById(id);
        if (interaction == null) {
            throw new BussinessException(ResultCode.INTERACTION_NOT_EXIST);
        }

        // 3. 越权校验（完美的 .equals 运用）
        if (!userId.equals(interaction.getUserId())) {
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }

        // 4. 执行删除
        int res = userBookInteractionMapper.deleteById(id);
        if (res <= 0) {
            // 或者是高并发下被别人先删了，报“不存在”比报“系统错误”更符合逻辑
            throw new BussinessException(ResultCode.INTERACTION_NOT_EXIST);
        }

         // 计算差值 (Delta)
        int ratingDelta = -1; // 修改操作，总评价人数永远不会变，差值是 0
        
        // 推荐数的差值 = 新状态(1或0) - 旧状态(1或0)
        // 比如：旧的是 0 (不推荐)，新的是 1 (推荐) -> 1 - 0 = +1 (数据库推荐数加1)
        // 比如：旧的是 1 (推荐)，新的是 0 (不推荐) -> 0 - 1 = -1 (数据库推荐数减1)
        int recommendDelta = -1;

        bookMapper.updateBookStatsAtomic(id, ratingDelta, recommendDelta);

        // 5. 别忘了方案 A 的精髓：发事件去删 Redis 缓存
        applicationEventpublisher.publishEvent(new InteractionChangedEvent(id));

        return true;
    }

    @Override
    public UserBookInteractionVO selectInteractionById(Long id) {
        // 1. 先查核心表（单表查询）
        UserBookInteraction interaction = userBookInteractionMapper.selectById(id);
        if (interaction == null) {
            throw new BussinessException(ResultCode.INTERACTION_NOT_EXIST);
        }

        // 2. 捞取用户信息（优雅处理空指针：不存在则给个默认值）
        UserInfo user = userMapper.selectById(interaction.getUserId());
        String userName = (user != null) ? user.getUserName() : "已注销用户";

        // 3. 捞取书籍信息
        BookInfo book = bookMapper.selectById(interaction.getBookId());
        String bookName = (book != null) ? book.getTitle() : "未知书籍";

        // 4. 💡 核心：把所有拼图攒齐后，最后一步一枪头构造出不可变的 Record VO！
        // 假设你的 Record 构造函数长这样，直接把实体类的字段和拼出来的名字一起传进去
        return new UserBookInteractionVO(
            interaction.getId(),
            interaction.getBookId(),
            userName,
            bookName,
            interaction.getReadingStatus(),
            interaction.getIsRecommended(),
            interaction.getOneSentenceComment() // 假设有评论字段
        );
    }

    // 记得加入验证 在查数据库之前 不然数据库语句报错
    // TODO: 可以优化成流式编程
    // -临时关联表 -并发查询 -WHERE id >= X AND id <= Y
    @Override
    public Page<UserBookInteractionVO> listShowInteraction(int page, int size, Long bookId) {
        // 1. 创建 MyBatis-Plus 的分页参数对象
        Page<UserBookInteraction> interactionPage = new Page<>(page, size);
        

        // 2. 构造查询条件
        LambdaQueryWrapper<UserBookInteraction> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserBookInteraction::getBookId, bookId)
            .orderByDesc(UserBookInteraction::getId);

        // 3. 执行分页查询
        userBookInteractionMapper.selectPage(interactionPage, wrapper);

        // 4. 安全防护：无数据则返回空分页
        List<UserBookInteraction> records = interactionPage.getRecords();
        if (records == null || records.isEmpty()) {
            return new Page<>(page, size);
        }

        //============= 5. 💡 【纯手工 for 循环版本】开始 =============
        
        // 【流变for 1】：提取去重后的用户 ID 集合
        Set<Long> userIds = new HashSet<>();
        for (UserBookInteraction interaction : records) {
            if (interaction.getUserId() != null) {
                userIds.add(interaction.getUserId()); // 利用 HashSet 自动去重的特性
            }
        }

        // 批量查用户表，并手工组装“用户字典 Map”
        Map<Long, String> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<UserInfo> users = userMapper.selectBatchIds(userIds);
            
            // 【流变for 2】：将 List<UserInfo> 手动转化为 Map<Long, String>
            for (UserInfo user : users) {
                if (user.getId() != null) {
                    userMap.put(user.getId(), user.getUserName());
                }
            }
        }

        // 查书籍名
        BookInfo book = bookMapper.selectById(bookId);
        String bookName = (book != null) ? book.getTitle() : "未知书籍";

        // 【流变for 3】：手工把当前页的 List<Entity> 转化为 List<VO>
        List<UserBookInteractionVO> voList = new ArrayList<>();
        for (UserBookInteraction interaction : records) {
            // 查字典拿用户名，拿不到给个默认值
            String userName = userMap.get(interaction.getUserId());
            if (userName == null) {
                userName = "已注销用户";
            }
            
            // 凑齐所有材料，一枪头 new 出不可变的 Record VO，塞进列表
            UserBookInteractionVO vo = new UserBookInteractionVO(
                interaction.getId(),
                interaction.getBookId(),
                userName,
                bookName,
                interaction.getReadingStatus(),
                interaction.getIsRecommended(),
                interaction.getOneSentenceComment());
            voList.add(vo);
        }
        // =============================================================

        // 6. 借壳生蛋：打包结果返回
        Page<UserBookInteractionVO> resultPage = new Page<>(page, size);
        resultPage.setTotal(interactionPage.getTotal());
        resultPage.setPages(interactionPage.getPages());
        resultPage.setRecords(voList);

        return resultPage;
    }
    
    
}
