package com.booklist.novel.common.result;

import lombok.Getter;

@Getter
public enum ResultCode {
    SUCCESS(200,"opration success"),
    REGISTER_ERROR(101,"注册失败"),
    ADD_USER_FAILED(102,"数据库添加用户失败"),
    LOGIN_ERROR(103,"用户名或密码不正确"),
    REPEAT_BOOK(104,"书籍已存在，不需要再插入"),
    BOOK_NOT_EXIST(105,"查找书籍不存在，请添加该书籍"),
    TAG_ERROR(106,"标签插入失败"),
    USER_BOOK_TAG_ERROR(107,"对该书添加标签失败"),
    NOT_RESLUT(108,"没有查询到相关结果，请检查"),
    INSUFFICIENT_PERMISSIONS(109,"没有足够的权限，请联系管理员！"),
    UPDATE_FILED(110,"更新失败，请检查！"),
    TAG_NOT_EXISTS(111,"标签不存在，请检查！"),
    TAG_EDIT_FAILED(112,"标签修改发生错误！"),
    RELATION_REPEAT(113,"你已添加过该条数据，请勿重复添加"),
    RELATION_ERROE(114,"标签-书籍错误"),
    RELATION_NOT_EXISTS(115,"标签关系不存在，请检查！！"),
    TOO_MANY_REQUESTS(116,"点击太多次，稍后再试！"),
    TOKEN_OUTDATED(117,"token已经过期 请重新登录"),
    LOGIN_ON_OTHER_DEVICE(118,"只能一台设备来登录"),
    INVALID_PARAMETER(119,"参数不合法，请重新检查"),
    INTERACTION_ERROR(120,"对互动操作失败"),
    UNAUTHORIZED(121,"未登录状态"),
    INTERACTION_NOT_EXIST(122,"互动条不存在，请重新添加"),
    USER_NOT_EXISTS(123,"用户不存在！！"),
    INTERACTION_ALREADY_EXIST(124,"您已评价过这本书，请勿重复操作"),
    BOOK_ADD_FAILED(125,"book添加失败"),
    FILE_NULL(126,"文件为空，文件不存在"),
    FILE_TO_LARGE(127,"文件太大，不能超过10MB"),
    FILE_DUPLICATE(128,"文件重复，文件已经被上传过了"),
    FILE_TYPE_ERROR(129,"文件类型错误");


    private final int code;
    private final String message;

    private ResultCode(int code, String message){
        this.code = code;
        this.message = message;
    }
}
