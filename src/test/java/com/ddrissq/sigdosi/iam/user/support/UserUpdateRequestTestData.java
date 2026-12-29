package com.ddrissq.sigdosi.iam.user.support;

import com.ddrissq.sigdosi.iam.user.dto.UserUpdateRequest;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class UserUpdateRequestTestData {

    public static UserUpdateRequest.UserUpdateRequestBuilder aRequest() {
        return UserUpdateRequest.builder();
    }

}
