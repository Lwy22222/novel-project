package com.booklist.novel.entity;


import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("user_info")
public class UserInfo extends BaseEntity{

    private String userName;

    private String nickName;

    private String password;

    private String phoneNumber;
    private String avatarUrl;
    private String description;
    private Integer type;


    public UserInfo(String nickName,String password){
        this.nickName = nickName;
        this.password = password;
    }

    @Override
    public String toString() {
        return "UserInfo [id=" + this.getId() + ", userName=" + userName + ", nickName=" + nickName + ", password=" + password
                + ", phoneNumber=" + phoneNumber + ", avatarUrl=" + avatarUrl + ", description=" + description
                + ", status=" + this.getStatus() + ", type=" + type + ", createTime=" + this.getCreateTime() + ", updateTime=" + this.getUpdateTime()
                + "]";
    }

    


}
