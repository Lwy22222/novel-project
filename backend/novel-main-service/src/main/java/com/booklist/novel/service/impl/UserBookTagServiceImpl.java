package com.booklist.novel.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.constant.RedisKeyConstants;
import com.booklist.novel.entity.BookInfo;
import com.booklist.novel.entity.TagInfo;
import com.booklist.novel.entity.UserBookTagRelation;
import com.booklist.novel.mapper.BookMapper;
import com.booklist.novel.mapper.TagMapper;
import com.booklist.novel.mapper.UserBookTagMapper;
import com.booklist.novel.model.response.BookListVO;
import com.booklist.novel.model.response.BookTagVO;
import com.booklist.novel.model.response.RelationByOwnVO;
import com.booklist.novel.model.response.TagRelationVO;
import com.booklist.novel.service.ITagService;
import com.booklist.novel.service.IUserBookTagService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserBookTagServiceImpl 
            extends ServiceImpl<UserBookTagMapper,UserBookTagRelation> 
            implements IUserBookTagService {

    
    // 字段注入
    /**
     * 对象创建之后通过反射注入
     * 无法使用 final
     * 可能在运行时报空指针（注入失败时）
     * 能够“掩盖”并允许简单的循环依赖
     */
    // @Autowired
    // BookMapper bookMapper;

    // @Autowired
    // TagMapper tagMapper;

    // @Autowired
    // UserBookTagMapper userBookTagMapper;

    // 构造函数注入
    /**
     * 对象创建之时必须传入参数
     * 可以使用 final（更安全）
     * 编译期/启动期报错（依赖缺失则无法启动）
     * 无法启动（强制你优化糟糕的设计）
     */
    private final BookMapper bookMapper;
    private final TagMapper tagMapper;
    private final UserBookTagMapper userBookTagMapper;
    private final ITagService tagService;
    private final RedisTemplate redisTemplate;
    
    // public UserBookTagService(BookMapper bookMapper,TagMapper tagMapper,UserBookTagMapper userBookTagMapper){
    //     this.tagMapper = tagMapper;
    //     this.bookMapper = bookMapper;
    //     this.userBookTagMapper = userBookTagMapper;
    // }
    
    @Override
    public boolean addTagToBook(Long bookId, Long tagId){
        Long userId = BaseContext.getCurrentId();

        LambdaQueryWrapper<BookInfo> bookWrapper = new LambdaQueryWrapper<>(); 
        bookWrapper.eq(BookInfo::getId,bookId);
        if (bookMapper.selectCount(bookWrapper) <= 0){
            throw new BussinessException(ResultCode.BOOK_NOT_EXIST);
        }

        LambdaQueryWrapper<TagInfo> tagWrapper = new LambdaQueryWrapper<>();
        tagWrapper.eq(TagInfo::getId, tagId);
        if (tagMapper.selectCount(tagWrapper) <= 0){
            throw new BussinessException(ResultCode.TAG_NOT_EXISTS);
        }

        LambdaQueryWrapper<UserBookTagRelation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserBookTagRelation::getUserId, userId)
                .eq(UserBookTagRelation::getBookId,bookId)
                .eq(UserBookTagRelation::getTagId, tagId);

        Long count = userBookTagMapper.selectCount(wrapper);
        if (count > 0){
            throw new BussinessException(ResultCode.RELATION_REPEAT);
        }

        UserBookTagRelation relation = new UserBookTagRelation();
        relation.setBookId(bookId);
        relation.setTagId(tagId);
        relation.setUserId(userId);
        userBookTagMapper.selectCount(null);
        int result = userBookTagMapper.insert(relation);
        if (result <= 0){
            throw new BussinessException(ResultCode.USER_BOOK_TAG_ERROR);
        }
        redisTemplate.delete(RedisKeyConstants.buildOneBookTagKey(bookId));
        return true;
    }

    /**
     * 实现一本书对应多个标签的功能
     * 实现这个功能：1.我需要先查询这个表里面同一书的id，和对应的tag的id
     *              2.我需要根据tag的id将tag的名称取出来
     *              3.我还需要统计这个表里面的数据，有多少人打了这个标签的数量
     * @param bookId
     * @return
     */
    @Override
    public List<BookTagVO> OneBookDetailTag(Long bookId){

        LambdaQueryWrapper<BookInfo> bookWrapper = new LambdaQueryWrapper<>();
        bookWrapper.eq(BookInfo::getId, bookId);
        if (bookMapper.selectCount(bookWrapper) <= 0){
            throw new BussinessException(ResultCode.BOOK_NOT_EXIST);
        }
        
        List<BookTagVO> res=userBookTagMapper.selectTagsByBookId(bookId);

        return res;
    }

    @Override
    public IPage<BookListVO> OneTagMuiltBook(int current,int size,Long tagId){
        LambdaQueryWrapper<TagInfo> tagWrapper = new LambdaQueryWrapper<>();
        tagWrapper.eq(TagInfo::getId, tagId);
        if (tagMapper.selectCount(tagWrapper) <= 0){
            throw new BussinessException(ResultCode.TAG_NOT_EXISTS);
        }

        // 1. 分页查出当前页的 Book ID 列表
        Page<Long> idPage = new Page<>(current, size);
        IPage<Long> bookIdPage = userBookTagMapper.selectBookByTagId(idPage, tagId);
        List<Long> bookIds = bookIdPage.getRecords();

        if (bookIds.isEmpty()) return new Page<>();

        // 2. 直接使用 Mapper 的 selectBatchIds，效果和 service.listByIds 一模一样
        List<BookInfo> books = bookMapper.selectBatchIds(bookIds);
        
        // 3. 批量查询标签（复用你写的 selectTagNameByBookId）
        // String idsStr = bookIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        List<Map<String,Object>> tagMaps = userBookTagMapper.selectTagNameByBookId(bookIds);
        // 4. 分组逻辑
        Map<Long, List<String>> bookTagMap = tagMaps.stream()
            .collect(Collectors.groupingBy(
                m -> ((Number) m.get("book_id")).longValue(),
                Collectors.mapping(m -> (String) m.get("name"), Collectors.toList())
            ));

        // 5. 拼装 Record
        List<BookListVO> result = books.stream().map(book -> new BookListVO(
            book.getId(),
            book.getTitle(),
            book.getAuthor(),
            book.getDescription(),
            book.getCoverUrl(),
            bookTagMap.getOrDefault(book.getId(), Collections.emptyList())
        )).collect(Collectors.toList());

        // 6. 返回分页结果
        Page<BookListVO> finalPage = new Page<>(current, size, bookIdPage.getTotal());
        return finalPage.setRecords(result);
    }

    @Override
    public boolean deleteRelation(Long id){
        Long userId = BaseContext.getCurrentId();

        UserBookTagRelation relation =  userBookTagMapper.selectById(id);

        if (relation == null){
            throw new BussinessException(ResultCode.RELATION_NOT_EXISTS);
        }

        if (!relation.getUserId().equals(userId)) {

            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }

        int res = userBookTagMapper.deleteById(id);
        
        if (res > 0){
            return true;
        }
        
        return false;
    }

    @Override
    public boolean editRelation(Long id,UserBookTagRelation relation){

        Long userId = BaseContext.getCurrentId();

        UserBookTagRelation oldRelation = userBookTagMapper.selectById(id);

        if (oldRelation == null){
            throw new BussinessException(ResultCode.RELATION_NOT_EXISTS);
        }

        if (!userId.equals(id)){
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }

        LambdaUpdateWrapper<UserBookTagRelation> updateWrapper = new LambdaUpdateWrapper<>();

        updateWrapper.eq(UserBookTagRelation::getId, oldRelation.getId())
                    .set(relation.getBookId() != null,UserBookTagRelation::getBookId, relation.getBookId())
                    .set(relation.getTagId() != null, UserBookTagRelation::getTagId,relation.getTagId());

        int res = userBookTagMapper.update(updateWrapper);

        if (res > 0) {
            return true;
        }
        return false;
    }

    /**
     * 用户查看自己打过的标签信息
     * 1.筛选出这个用户的所有标签
     * 2.按照bookId进行分组
     * 3.去bookId 中去找对应的书名
     * 4.去tagId 中找对应的标签名
     * @param current
     * @param size
     * @param clientId
     * @return
     */
    @Override
    public Page<RelationByOwnVO> showOwnRelation(int current, int size, Long clientId){

        Long userId = BaseContext.getCurrentId();

        if (!userId.equals(clientId)){
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }

        //1.得到对应的书的分页
        Page<Long> idPage = new Page<>(current, size);
        IPage<Long> bookid = userBookTagMapper.selectBookIdByUserId(idPage, clientId);
        List<Long> bookIdList =bookid.getRecords();

        //2.查书的详细信息
        List<BookInfo> books = bookMapper.selectBatchIds(bookIdList);

        //3.根据书ID我要去查对应的relation得到tag的名字
        List<Map<String,Object>> tagList = userBookTagMapper.selectTagNameByBookId1(bookIdList);

        //4.我要对我得到的(书-标签)列表进行转换为map
        Map<Long,List<TagRelationVO>> tagMap = tagList.stream().collect(Collectors.groupingBy(
            m->((Number) m.get("Book_id")).longValue(),
            Collectors.mapping(m->new TagRelationVO(((Number)m.get("id")).longValue(),(String)m.get("name")),Collectors.toList())
        ));

        //5.拼接record
        List<RelationByOwnVO> reslut = books.stream().map(book-> new RelationByOwnVO(
            book.getId(),
            book.getTitle(), 
            tagMap.getOrDefault(book.getId(), Collections.emptyList())      
        )).collect(Collectors.toList());
        
        Page<RelationByOwnVO> finalPage = new Page<>(current, size,bookid.getTotal());
        return finalPage.setRecords(reslut);

    }

    @Transactional(rollbackFor = Exception.class)
    public void bindTagsToBook(Long bookId, List<String> inputTagNames) {
        if (inputTagNames == null || inputTagNames.isEmpty()) return;

        Long userId = BaseContext.getCurrentId();

        // 去重并过滤空字符串
        List<String> cleanNames = inputTagNames.stream()
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .distinct()
                .toList();

        // -------------------------------------------------------------
        // 步骤 1：【一次性批量查询】查出数据库里已经存在的标签
        // -------------------------------------------------------------
        List<TagInfo> existingTags = tagMapper.selectList(
            new LambdaQueryWrapper<TagInfo>().in(TagInfo::getName, cleanNames)
        );

        // 用 Map 存起来，方便后面快速对比和取 ID  <TagName, TagId>
        Map<String, Long> tagNameIdMap = existingTags.stream()
                .collect(Collectors.toMap(TagInfo::getName, TagInfo::getId));

        // -------------------------------------------------------------
        // 步骤 2：【找出缺失的，批量补全】找出数据库里没有的新标签
        // -------------------------------------------------------------
        List<TagInfo> newTagsToInsert = new ArrayList<>();
        for (String name : cleanNames) {
            if (!tagNameIdMap.containsKey(name)) { // 数据库里没有
                TagInfo newTag = new TagInfo();
                newTag.setName(name);
                newTag.setUploader(userId);
                newTagsToInsert.add(newTag);
            }
        }

        // 如果有新标签，批量插入数据库
        if (!newTagsToInsert.isEmpty()) {
            tagService.saveBatch(newTagsToInsert); // MyBatis-Plus 批量插入
            // 插入后，MyBatis-Plus 会自动把生成的 ID 回写到 newTag 对象里
            for (TagInfo tag : newTagsToInsert) {
                tagNameIdMap.put(tag.getName(), tag.getId()); // 把新标签的 ID 也收集起来
            }
        }

        // -------------------------------------------------------------
        // 步骤 3：【统一批量绑定】此时所有标签的 ID 都齐了，批量写关联表
        // -------------------------------------------------------------
        List<UserBookTagRelation> relations = tagNameIdMap.values().stream().map(
            tagId -> {
            UserBookTagRelation relation = new UserBookTagRelation();
            relation.setBookId(bookId);
            relation.setTagId(tagId);
            relation.setUserId(userId);
            return relation;
        }).toList();


        this.saveBatch(relations); // 一次性批量写入关联表
}
    
}
