package com.booklist.novel.commen.utils;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.booklist.novel.common.utils.JwtUtil;

@SpringBootTest
public class JwtUtilsTest {

    @Autowired
    JwtUtil jwtUtil;

    @Test
    void JwtTest(){
        long userID = 123456L;
        String token = jwtUtil.createToken(userID);
        System.out.println("得到的token:" + token);

        Long paradUserId = jwtUtil.parseToken(token);
        System.out.println("匹配得到的UserID"+ paradUserId);

        if (paradUserId.equals(userID)){
            System.out.println("匹配成功");
        }else{
            System.out.println("匹配失败");
        }
    }
}
