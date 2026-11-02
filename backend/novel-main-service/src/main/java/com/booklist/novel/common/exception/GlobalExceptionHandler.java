package com.booklist.novel.common.exception;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.booklist.novel.common.result.Result;

@RestControllerAdvice // 这是一个特殊的拦截器，专门拦截所有 Controller 抛出的异常
public class GlobalExceptionHandler {
    @ExceptionHandler(BussinessException.class) // 只要是 BusinessException，就由我来处理
    public Result handleBusinessException(BussinessException e) {
        // 1. 从异常里拿到你存进去的 ResultCode
        // 2. 包装成 Result 对象返回给前端
        return Result.error(e.getResultCode());
    }
}
