package com.booklist.novel.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
import java.lang.annotation.RetentionPolicy;
/**
 * 自定义注解：标识不需要 JWT 鉴权的 RESTful 接口
 */
@Target(ElementType.METHOD)          // 明确这个标签只能贴在“方法”上面
@Retention(RetentionPolicy.RUNTIME)    // 确保这个标签在程序运行的时候还能被拦截器读取到
public @interface NoAuth {
}