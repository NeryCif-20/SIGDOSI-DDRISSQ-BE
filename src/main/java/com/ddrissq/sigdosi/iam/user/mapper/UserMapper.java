package com.ddrissq.sigdosi.iam.user.mapper;

import com.ddrissq.sigdosi.common.mapping.annotation.IgnoreBaseFields;
import com.ddrissq.sigdosi.common.mapping.util.StringFunctions;
import com.ddrissq.sigdosi.iam.role.controller.RoleController;
import com.ddrissq.sigdosi.iam.user.dto.*;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserProfile;
import org.mapstruct.*;

@Mapper(uses = {RoleController.class, StringFunctions.class})
public interface UserMapper {

    @Mapping(target = "role", ignore = true)
    @Mapping(target = "profile", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "email", source = "email", qualifiedByName = "toLowerCase")
    User toUser(UserCreateRequest request);

    @Mapping(target = "user", ignore = true)
    @Mapping(target = "avatar", ignore = true)
    @Mapping(target = "fullName", ignore = true)
    UserProfile toProfile(UserCreateRequest request);

    @Mapping(target = "cui", source = "profile.cui")
    @Mapping(target = "firstName", source = "profile.firstName", qualifiedByName = "capitalize")
    @Mapping(target = "lastName", source = "profile.lastName", qualifiedByName = "capitalize")
    @Mapping(target = "avatar", source = "profile.avatar")
    @Mapping(target = "phoneNumber", source = "profile.phoneNumber")
    UserResponse toResponse(User user);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @IgnoreBaseFields
    @UserUpdateMappings
    void updateUser(UserUpdateRequest request, @MappingTarget User user);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @IgnoreBaseFields
    @UserUpdateMappings
    void updateProfile(UserProfileUpdateRequest request, @MappingTarget User user);

    default void update(UserUpdateData data, User user) {
        switch (data) {
            case UserUpdateRequest request -> updateUser(request, user);
            case UserProfileUpdateRequest request -> updateProfile(request, user);
        }
    }

}
