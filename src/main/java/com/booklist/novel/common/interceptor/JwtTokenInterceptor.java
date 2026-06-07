package com.booklist.novel.common.interceptor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.booklist.novel.annotation.NoAuth;
import com.booklist.novel.common.context.BaseContext;
import com.booklist.novel.common.utils.JwtUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class JwtTokenInterceptor implements HandlerInterceptor {

    @Autowired
    private JwtUtil jwtUtil;
    

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        
       // 下面是开始拦截的过程
        log.info("当前拦截到的路径是: {}", request.getRequestURI());

        // 1. 从请求头中获取 token
        String token = request.getHeader("Authorization");

        // =================【手术一：获取自定义注解】=================
        HandlerMethod handlerMethod = (HandlerMethod) handler;
        NoAuth noAuth = handlerMethod.getMethodAnnotation(NoAuth.class);

        // 2. 校验 token
        try {
            log.info("正在校验token: {}", token);
            
            // =================【手术二：针对 NoAuth 的温和处理】=================
            if (noAuth != null && (token == null || token.isEmpty())) {
                log.info("该接口允许游客访问，且未检测到token，直接放行");
                return true; // 【情况A：允许游客，且没带token，直接放行】
            }

            // 无论是常规接口，还是贴了@NoAuth但带了token的接口，一律走这行解析！
            Long userId = jwtUtil.parseToken(token); 
            
            // 3. 将解析出来的 userId 存入当前线程
            BaseContext.setCurrentId(userId); 
            
            log.info("当前用户ID: {}, 身份校验通过，放行", userId);
            return true; 
            
        } catch (Exception ex) {
            // 4. 校验失败
            log.error("身份校验失败: {}", ex.getMessage());
            response.setStatus(401);
            return false; 
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
            @Nullable Exception ex) throws Exception {
        BaseContext.removeCurrentId();
    }

    
}
