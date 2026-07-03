package com.booklist.novel.service;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.booklist.novel.entity.UserBookInteraction;
import com.booklist.novel.model.request.UserBookInteractionCreateDTO;
import com.booklist.novel.model.request.UserBookInteractionUpdateDTO;
import com.booklist.novel.model.response.UserBookInteractionVO;

public interface IUserBookInteractionService extends IService<UserBookInteraction> {
    public Long addInteraction(UserBookInteractionCreateDTO bookinteraction);
    public boolean updateInteraction(UserBookInteractionUpdateDTO userBookInteractionDTO);
    public boolean deleteInteraction(Long id);
    public UserBookInteractionVO selectInteractionById(Long id);
    public Page<UserBookInteractionVO> listShowInteraction(int page, int size, Long bookId);



}
