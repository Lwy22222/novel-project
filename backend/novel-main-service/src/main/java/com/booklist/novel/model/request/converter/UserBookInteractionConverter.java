package com.booklist.novel.model.request.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.booklist.novel.entity.UserBookInteraction;
import com.booklist.novel.model.request.UserBookInteractionCreateDTO;
import com.booklist.novel.model.request.UserBookInteractionUpdateDTO;
import com.booklist.novel.model.response.UserBookInteractionVO;

@Mapper(componentModel = "spring") // componentModel="spring" 让它变成 Spring 管理的 Bean
public interface UserBookInteractionConverter {

    // DTO 转 Entity：createTime 字段因为 DTO 里没有，MapStruct 在编译时会不理它（保持 null
    UserBookInteraction toEntity(UserBookInteractionCreateDTO dto);

    UserBookInteraction toEntity(UserBookInteractionUpdateDTO dto);

    void updateEntityFromDto(UserBookInteractionUpdateDTO dto, @MappingTarget UserBookInteraction entity);

    // Entity 转 DTO
    @Mapping(target = "id", ignore = true)
    UserBookInteractionUpdateDTO toDto(UserBookInteraction entity);

    UserBookInteractionVO toVO(UserBookInteraction entity);


}
