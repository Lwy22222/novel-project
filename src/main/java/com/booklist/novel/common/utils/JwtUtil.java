package com.booklist.novel.common.utils;

import java.util.Date;

import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

@Component
public class JwtUtil {
    private static final String SECRET_KEY = "your_very_secure_and_long_secret_key_for_book_shield_project";
    private static final long EXPIRATION_TIME = 86400000;

    // 1. 生成 Token（把 userId 存进去）
    public String createToken(Long userId) {
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + EXPIRATION_TIME))
                .signWith(Keys.hmacShaKeyFor(SECRET_KEY.getBytes()), SignatureAlgorithm.HS256)
                .compact();
    }

    // 2. 解析 Token（拿到 userId）
    /**
     * 
     * @param token
     * @process :
     *  parserBuilder()：启动解析器生产线。
        .setSigningKey(...)：把“模具”（密钥）装上去。
        .build()：组装好这台解析机器。
        .parseClaimsJws(token)：把那串 Token 扔进机器里去拆解、校验。
        .getBody()：最后取出里面装的东西（Claims，包含 userId 等信息）。
     * @return
      */
    public Long parseToken(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(Keys.hmacShaKeyFor(SECRET_KEY.getBytes()))
                .build()
                .parseClaimsJws(token)
                .getBody();
        return Long.parseLong(claims.getSubject());
    }
}
