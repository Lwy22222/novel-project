package com.booklist.novel.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.booklist.novel.entity.TagInfo;

@Repository
public class TagRepository {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    public int addTag(String name){
        String sql = "insert into tag (name) values (?) on duplicate key update status = 0";

        return jdbcTemplate.update(sql,name);
    }
    
    public int updateTag(TagInfo tag){
        
        StringBuilder sql = new StringBuilder("update tag_info set");

        List<Object> param = new ArrayList<>();

        if (tag.getStatus() != null){
            sql.append("status = ?, ");
            param.add(tag.getStatus());
        }

        if (tag.getLevel() != null){
            sql.append("level = ?, ");
            param.add(tag.getLevel());
        }

        if (tag.getDescription() != null){
            sql.append("description = ?, ");
            param.add(tag.getDescription());
        }

        if (tag.getUseCount() != null){
            sql.append("use_count = ?, ");
            param.add(tag.getUseCount());
        }

        if (param.isEmpty()){
            return -1;
        }

        sql.delete(sql.length() - 2, sql.length());
        sql.append("where id = ?");
        param.add(tag.getId());

        return jdbcTemplate.update(sql.toString(),param.toArray());

    }
}
