package com.ddrissq.sigdosi.iam.auth.support;

import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshToken;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.Instant;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RefreshTokenTestData {

    public static RefreshToken.RefreshTokenBuilder aRefreshToken() {
        return RefreshToken.builder()
                .tokenHash(TOKEN_HASH)
                .familyId(FAMILY_ID)
                .expiresAt(Instant.now().plus(TIME_TO_LIVE));
    }

}
