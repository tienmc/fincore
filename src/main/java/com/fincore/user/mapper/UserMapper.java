package com.fincore.user.mapper;

import com.fincore.user.dto.response.UserResponse;
import com.fincore.user.entity.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {

    UserResponse toResponse(User user);
}
