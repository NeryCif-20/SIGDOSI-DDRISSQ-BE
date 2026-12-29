package com.ddrissq.sigdosi.iam.user.support;

import com.ddrissq.sigdosi.iam.user.dto.UserResponse;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class UserResponseTestData {

    public static UserResponse.UserResponseBuilder aResponse() {
        return UserResponse.builder()
                .id(ID)
                .email(EMAIL)
                .status(UserStatus.ACTIVE)
                .cui(CUI)
                .firstName(FIRST_NAME)
                .lastName(LAST_NAME)
                .phoneNumber(PHONE_NUMBER);
    }

}
