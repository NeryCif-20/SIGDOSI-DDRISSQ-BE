package com.ddrissq.sigdosi.iam.user.dto;

public sealed interface UserUpdateData permits UserUpdateRequest, UserProfileUpdateRequest {
    String email();
    String cui();
    String firstName();
    String lastName();
    String phoneNumber();
}
