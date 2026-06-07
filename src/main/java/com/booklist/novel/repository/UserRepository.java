package com.booklist.novel.repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.util.Assert;

import com.booklist.novel.common.exception.BussinessException;
import com.booklist.novel.common.result.ResultCode;
import com.booklist.novel.entity.UserInfo;

@Repository
public class UserRepository {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Long AddUser(String nickName,String password){
        try {
            String insertSql = "insert into user_info (username,nickname,password) values (?,?,?)";

        GeneratedKeyHolder keyHolder = new GeneratedKeyHolder(); 

        jdbcTemplate.update(connection -> {
            // 参数 1: SQL 语句
            // 参数 2: 明确标记我们需要返回生成的键
            PreparedStatement ps = connection.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS);
            
            // 手动填充参数（注意：JDBC 索引从 1 开始）
            ps.setString(1, nickName);
            ps.setString(2, nickName);
            ps.setString(3, password);
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();

        if (key == null){
            return null;
        }

        Long generateId = key.longValue();
        
        return generateId;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;

        
    }

    public UserInfo selectById(Long id){

        String sql = "select * from user_info where id = ? and status = 1";
        try {
            UserInfo userInfo = jdbcTemplate.queryForObject(
            sql, 
            new BeanPropertyRowMapper<>(UserInfo.class),
            id);
        return userInfo;
        } catch (EmptyResultDataAccessException e) {
            System.out.println("查询失败：用户不存在或状态异常，ID: " + id);
            throw new BussinessException(ResultCode.NOT_RESLUT);
        }
        
    }

    public UserInfo SelectByUserName(String userName, String password){
        String sql = "select * from user_info where userName = ? and status = 1";

        // lamada 表达式，其中rs为结果，rowNum是指针
        try {
            UserInfo userInfo = jdbcTemplate.queryForObject(
            sql,
            new BeanPropertyRowMapper<>(UserInfo.class),
            userName);
            return userInfo;
        } catch (EmptyResultDataAccessException e) {
            e.printStackTrace();
            return null;
        }
        
    }

    public int updateUser(UserInfo userinfo){
        StringBuilder sql = new StringBuilder("update user_info set ");
        List<Object> param = new ArrayList<>();

        if (userinfo.getUserName() != null){
            sql.append("username= ?, ");
            param.add(userinfo.getUserName());
        }

        if (userinfo.getNickName() != null){
            sql.append("nickname= ?, ");
            param.add(userinfo.getNickName());
        }

        if (userinfo.getPassword() != null){
            sql.append("password= ?, ");
            param.add(userinfo.getPassword());
        }

        if (userinfo.getAvatarUrl() != null){
            sql.append("avatar_url= ?, ");
            param.add(userinfo.getAvatarUrl());
        }

        if (userinfo.getPhoneNumber() != null){
            sql.append("phone_number= ?, ");
            param.add(userinfo.getPhoneNumber());
        }

        if (userinfo.getDescription() != null){
            sql.append("description= ?, ");
            param.add(userinfo.getDescription());
        }

        if (userinfo.getStatus() != null){
            sql.append("status= ?, ");
            param.add(userinfo.getStatus());
        }

        if (userinfo.getType() != null){
            sql.append("type= ?, ");
            param.add(userinfo.getType());
        }

        if (param.isEmpty()){
            return 0;
        }

        sql.delete(sql.length()-2, sql.length());
        sql.append(" where id = ?");
        param.add(userinfo.getId());

        System.out.println(param);
        System.out.println(sql);
        Assert.notNull(sql, "the sql must be not null!");

        return jdbcTemplate.update(sql.toString(),param.toArray());
        
    }





}
