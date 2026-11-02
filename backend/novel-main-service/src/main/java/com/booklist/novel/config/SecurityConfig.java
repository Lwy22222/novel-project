package com.booklist.novel.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * @Configuration: 标记为配置类，会被CGLIB代理以保证Bean的单例性（八股点）
 * @Bean: 手动将第三方库的对象注入Spring容器
 */
@Configuration
public class SecurityConfig {

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {

    return new BCryptPasswordEncoder();

    }
}
