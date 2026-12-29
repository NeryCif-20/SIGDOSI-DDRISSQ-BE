package com.ddrissq.sigdosi.iam.user.mapper;

import org.mapstruct.Mapping;

import java.lang.annotation.*;

@Documented
@Retention(value = RetentionPolicy.CLASS)
@Target(value = ElementType.METHOD)
@Mapping(target = "role", ignore = true)
@Mapping(target = "status", ignore = true)
@Mapping(target = "passwordHash", ignore = true)
@Mapping(target = "email", source = "email", qualifiedByName = "toLowerCase")
@Mapping(target = "profile.cui", source = "cui")
@Mapping(target = "profile.firstName", source = "firstName", qualifiedByName = "capitalize")
@Mapping(target = "profile.lastName", source = "lastName", qualifiedByName = "capitalize")
@Mapping(target = "profile.phoneNumber", source = "phoneNumber", qualifiedByName = "sanitizePlainText")
@Mapping(target = "profile.fullName", ignore = true)
public @interface UserUpdateMappings {
}
