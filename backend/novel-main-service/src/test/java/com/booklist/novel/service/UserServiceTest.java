package com.booklist.novel.service;


import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.booklist.novel.model.response.UserVO;

@SpringBootTest
public class UserServiceTest {

    @Autowired
    IUserService userService;

    // 注意：解密的时候，应该是先明文，第二个参数是密文
    @Test
    void loginTest(){
         UserVO resUser = userService.login("Lucy8", "123456");
         System.out.println(resUser);
    }

}
