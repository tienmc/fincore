package com.fincore.auth.mapper;

import com.fincore.auth.dto.request.RegisterRequest;
import com.fincore.auth.dto.response.UserResponse;
import com.fincore.auth.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.UUID;
import java.time.Instant;

@Mapper(componentModel = "spring", imports = {UUID.class, Instant.class})
public interface UserMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "passwordHash", source = "registerRequest.password", ignore = true)
    User toEntity(RegisterRequest registerRequest);

    UserResponse toResponse(User user);
}
