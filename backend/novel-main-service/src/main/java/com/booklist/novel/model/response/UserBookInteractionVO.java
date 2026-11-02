package com.booklist.novel.model.response;



public record UserBookInteractionVO(
    Long id,
    Long bookId,
    String userName,
    String bookName, 
    Integer readingStatus,
    Integer isRecommended,
    String oneSentenceComment) {
}
       
   
