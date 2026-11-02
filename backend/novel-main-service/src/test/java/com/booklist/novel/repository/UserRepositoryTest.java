package com.booklist.novel.repository;


import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.booklist.novel.entity.UserInfo;

@SpringBootTest
class UserRepositoryTest {
    @Autowired
    UserRepository userRepository;

    @Test
    @Transactional // 极力推荐：测试运行完后自动回滚，不会在数据库留下垃圾数据
    void loginTest(){
        UserInfo userInfo = new UserInfo("EnuDog2", "123456");
        userInfo.setPhoneNumber("18988719010");
        long id = 2;
        userInfo.setId(id);
        int result = userRepository.updateUser(userInfo);
        System.out.println(result);
        
    }
    @Test
    @Transactional // 极力推荐：测试运行完后自动回滚，不会在数据库留下垃圾数据
    void registerTest(){
        Long id = userRepository.AddUser("jack", "13579");
        System.out.println(id);

        String userName = "jack" + String.valueOf(id);

        UserInfo user = new UserInfo();

        user.setId(id);

        user.setUserName(userName);
        

        int res = userRepository.updateUser(user);

        if (res > 0){
            System.out.println("成功");
        }else{

       System.out.println("update失败");
        }
        
    }
}
