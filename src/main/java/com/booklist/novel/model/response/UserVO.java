package com.booklist.novel.model.response;

public record UserVO(
    Long id,
    String userName,
    String nickName,
    String avaterUrl,
    String descption) {

}
