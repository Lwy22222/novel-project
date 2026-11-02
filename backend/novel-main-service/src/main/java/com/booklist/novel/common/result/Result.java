package com.booklist.novel.common.result;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Result {
    public int code;
    public String message;
    public Object data;

    public Result(){

    }

    public Result(int code,String message, Object data){
        this.code = code;
        this.message = message;
        this.data = data;

    }

    public static Result success(Object object){
        return (new Result(200,"成功", object));
    }

    public static Result error(ResultCode resultcode){
        return (new Result(resultcode.getCode(),resultcode.getMessage(), null));
    }
}
