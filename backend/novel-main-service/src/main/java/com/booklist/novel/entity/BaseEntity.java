package com.booklist.novel.entity;

import java.sql.Timestamp;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;

import lombok.Data;

@Data
public class BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;

    // @TableField(fill = FieldFill.INSERT)
    @TableField(insertStrategy = FieldStrategy.NEVER)
    private Timestamp createTime;

    // @TableField(fill = FieldFill.INSERT_UPDATE)
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Timestamp updateTime;

    @TableLogic(value = "1",delval = "0")
    private Integer status;  
}
