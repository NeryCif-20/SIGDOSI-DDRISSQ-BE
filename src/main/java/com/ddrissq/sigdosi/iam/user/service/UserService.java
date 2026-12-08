package com.ddrissq.sigdosi.iam.user.service;

import com.ddrissq.sigdosi.iam.user.dto.*;
import com.ddrissq.sigdosi.iam.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface UserService {

    UserResponse get(UUID id);
    UserResponse create(UserCreateRequest request);
    UserResponse update(UUID id, UserUpdateRequest request);
    Page<UserResponse> getAll(UserSearchRequest request, Pageable pageable);
    UserResponse get();
    UserResponse update(UserProfileUpdateRequest request);
    void updatePassword(UserPasswordUpdateRequest request);
    UserResponse updateAvatar(UserAvatarUpdateRequest request);
    UserResponse deleteAvatar();
    User getByIdOrThrow(UUID id);
    User getByEmailOrThrow(String email);

}
