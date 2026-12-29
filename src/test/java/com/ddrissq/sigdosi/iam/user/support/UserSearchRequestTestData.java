package com.ddrissq.sigdosi.iam.user.support;

import com.ddrissq.sigdosi.iam.user.dto.UserSearchRequest;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.Set;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.FIRST_NAME;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class UserSearchRequestTestData {

    public static UserSearchRequest.UserSearchRequestBuilder aUserSearchRequest() {
        return UserSearchRequest.builder()
                .search(FIRST_NAME)
                .statuses(Set.of(UserStatus.ACTIVE));
    }

}
