package com.booklist.novel.service.impl;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.TagInfo;
import com.booklist.novel.mapper.TagMapper;
import com.booklist.novel.model.request.TagDOT;
import com.booklist.novel.model.response.TagVO;
import com.booklist.novel.service.ITagService;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@AllArgsConstructor
public class TagServiceImpl
            extends ServiceImpl<TagMapper,TagInfo>
            implements ITagService {

    // @Autowired
    // TagMapper tagMapper;
    private final TagMapper tagMapper;

    public Boolean addTag(TagInfo tag){
        Long userId = BaseContext.getCurrentId();

        TagInfo tagInfo = new TagInfo();
        tagInfo.setName(tag.getName());
        tagInfo.setUploader(userId);
        tagInfo.setDescription(tag.getDescription());
        int res = tagMapper.insert(tagInfo);
        if (res>0){
            return true;
        }
        throw new BussinessException(ResultCode.TAG_ERROR);
    }

    @Override
    public Boolean editTag(Long id,TagDOT tag){
        Long userId = BaseContext.getCurrentId();

        TagInfo oldTag = tagMapper.selectById(id);

        // 旧书签查询
        if (oldTag == null){
            throw new BussinessException(ResultCode.TAG_NOT_EXISTS);
        }
        // 权限查询
        if (!oldTag.getUploader().equals(userId)){
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }
        // 更新
        TagInfo newTag = new TagInfo();
        newTag.setName(tag.name());
        newTag.setDescription(tag.description());
        
        if (tagMapper.updateById(newTag)>0){
            return true;
        }

        throw new BussinessException(ResultCode.TAG_EDIT_FAILED);
    }

    @Override
    public Boolean deleteTag(Long tagId){
        Long userId = BaseContext.getCurrentId();

        TagInfo tag = tagMapper.selectById(tagId);

        if (tag == null){
            throw new BussinessException(ResultCode.TAG_NOT_EXISTS);
        }

        if (!tag.getUploader().equals(userId)){
            throw new BussinessException(ResultCode.INSUFFICIENT_PERMISSIONS);
        }

        int res = tagMapper.deleteById(tagId);

        if (res > 0){
            return true;
        }

        throw new BussinessException(ResultCode.TAG_ERROR);
    }

    @Override
    public List<TagVO> selectTag(String name){
        LambdaQueryWrapper<TagInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(name != null,TagInfo::getName, name)
                .orderByAsc(TagInfo::getUseCount);

        List<TagInfo> tag_list = tagMapper.selectList(wrapper);

        if (tag_list == null){
            throw new BussinessException(ResultCode.TAG_NOT_EXISTS);
        }
        List<TagVO> result = new ArrayList<>();

        for (TagInfo tagInfo : tag_list) {
            result.add(new TagVO(
                tagInfo.getId(), 
                tagInfo.getName(), 
                tagInfo.getUseCount(), 
                tagInfo.getDescription()));
        }
        return result;
    }

    // public List<TagVO> selectAllTags(){
    //     LambdaQueryWrapper<TagInfo> wrapper = new LambdaQueryWrapper<>();
    //     wrapper.eq(1, TagInfo::getStatus,);
    // }




    
}
