package com.booklist.novel.event;

public class InteractionChangedEvent {
    private final Long bookId;

    // 构造函数
    public InteractionChangedEvent(Long bookId) {
        this.bookId = bookId;
    }

    // 只提供 Getter 方法即可，因为事件一旦发出，内容是不允许被篡改的
    public Long getBookId() {
        return bookId;
    }
}
