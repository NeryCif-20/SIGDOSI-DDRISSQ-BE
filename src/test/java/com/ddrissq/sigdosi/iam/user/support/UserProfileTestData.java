package com.ddrissq.sigdosi.iam.user.support;

import com.ddrissq.sigdosi.iam.user.model.UserProfile;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class UserProfileTestData {

    public static UserProfile.UserProfileBuilder aProfile() {
        return UserProfile.builder()
                .cui(CUI)
                .firstName(FIRST_NAME)
                .lastName(LAST_NAME)
                .phoneNumber(PHONE_NUMBER);
    }

}
