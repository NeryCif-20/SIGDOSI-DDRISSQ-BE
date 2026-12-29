package com.ddrissq.sigdosi.iam.user.support;

import com.ddrissq.sigdosi.iam.role.support.RoleTestConstants;
import com.ddrissq.sigdosi.iam.user.dto.UserCreateRequest;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class UserCreateRequestTestData {

    public static UserCreateRequest.UserCreateRequestBuilder aRequest() {
        return UserCreateRequest.builder()
                .role(RoleTestConstants.ID)
                .email(EMAIL)
                .cui(CUI)
                .firstName(FIRST_NAME)
                .lastName(LAST_NAME)
                .phoneNumber(PHONE_NUMBER);
    }

}
