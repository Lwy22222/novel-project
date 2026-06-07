package com.booklist.novel.common.exception;

import com.booklist.novel.common.result.ResultCode;

public class BussinessException extends RuntimeException{

    public final ResultCode resultCode;

    public BussinessException(ResultCode resultcode){
        // super ？？？ 什么意思？？？？ 干什么
        super(resultcode.getMessage());
        this.resultCode = resultcode;
    }

    public ResultCode getResultCode(){
        return resultCode;
    }

}
