package com.booklist.novel.common.utils;

import java.util.Date;

import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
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
            try {
            // 如果 token 为空或者全是有空格，直接触发异常或返回 null，防止底层报 IllegalArgumentException
            if (token == null || token.trim().isEmpty()) {
                return null;
            }

            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(Keys.hmacShaKeyFor(SECRET_KEY.getBytes()))
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
                    
            return Long.parseLong(claims.getSubject());
            
            } catch (JwtException e) {
            // 一网打尽！不论是 ExpiredJwtException(过期)、MalformedJwtException(格式不对)
            // 还是新老版本的各种签名异常(SignatureException/MessageVerificationException)
            // 只要解析失败，全部归为 null
            return null;
            } catch (Exception e) {
                // 预防非 JWT 引起的其他意外空指针等未知错误
                return null;
            }
    }

    /**
     * 工业级扩展 1：提取公共的 Claims 解析方法
     */
    public Claims getClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(Keys.hmacShaKeyFor(SECRET_KEY.getBytes()))
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public long getRemainingTimeInSeconds(String token) {
        try {
            Claims claims = getClaims(token);
            Date expiration = claims.getExpiration(); // 拿到 JWT 里面写死的过期绝对时间
            long remainingMillis = expiration.getTime() - System.currentTimeMillis();
            return remainingMillis > 0 ? remainingMillis / 1000 : 0;
        } catch (Exception e) {
            // 如果解析直接报错（说明 Token 本身就是伪造的或已经过了 24 小时），残余寿命直接归零
            return 0;
        }
    }
}
