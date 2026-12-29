package com.ddrissq.sigdosi.iam.user.support;

import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.EMAIL;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.PASSWORD_HASH;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class UserTestData {

    public static User.UserBuilder aUser() {
        return User.builder()
                .email(EMAIL)
                .passwordHash(PASSWORD_HASH)
                .status(UserStatus.ACTIVE);
    }

}
