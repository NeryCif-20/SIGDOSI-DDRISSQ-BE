package com.ddrissq.sigdosi.iam.auth.support;

import com.ddrissq.sigdosi.iam.auth.model.PasswordSetupAction;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordToken;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.Instant;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.TIME_TO_LIVE;
import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.TOKEN_HASH;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PasswordTokenTestData {

    public static PasswordToken.PasswordTokenBuilder aPasswordToken() {
        return PasswordToken.builder()
                .tokenHash(TOKEN_HASH)
                .purpose(PasswordSetupAction.SET)
                .expiresAt(Instant.now().plus(TIME_TO_LIVE));
    }

}
