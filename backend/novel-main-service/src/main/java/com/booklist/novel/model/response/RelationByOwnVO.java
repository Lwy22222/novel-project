package com.booklist.novel.model.response;

import java.util.List;


// 注意：这是一个不合理的结构！！！！relation_id 就是一个一对一的关系；但是List<String> tag又是一个一对多的关系，根本就没办法实现！！！
// public record RelationByOwnDOV(
//     Long id,
//     String title,
//     List<String> tag) {
// }

public record RelationByOwnVO(
    Long bookId,
    String title,
    List<TagRelationVO> tag
) {
}


