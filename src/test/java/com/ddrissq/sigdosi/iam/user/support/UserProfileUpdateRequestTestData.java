package com.ddrissq.sigdosi.iam.user.support;

import com.ddrissq.sigdosi.iam.user.dto.UserProfileUpdateRequest;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class UserProfileUpdateRequestTestData {

    public static UserProfileUpdateRequest.UserProfileUpdateRequestBuilder aRequest() {
        return UserProfileUpdateRequest.builder();
    }

}
