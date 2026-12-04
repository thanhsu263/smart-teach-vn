package com.smartteach.user.mapper;

import com.smartteach.user.dto.AdminUserResponse;
import com.smartteach.user.dto.UserResponse;
import com.smartteach.user.entity.User;
import java.time.Instant;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface UserMapper {

    @Mapping(target = "pro", expression = "java(user.hasPro(now))")
    UserResponse toResponse(User user, @Context Instant now);

    @Mapping(target = "pro", expression = "java(user.hasPro(now))")
    AdminUserResponse toAdminResponse(User user, @Context Instant now);
}
