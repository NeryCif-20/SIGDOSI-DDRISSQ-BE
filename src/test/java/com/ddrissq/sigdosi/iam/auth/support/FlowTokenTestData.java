package com.ddrissq.sigdosi.iam.auth.support;

import com.ddrissq.sigdosi.iam.auth.flowtoken.model.FlowToken;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.Instant;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.TIME_TO_LIVE;
import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.TOKEN_HASH;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class FlowTokenTestData {

    public static FlowToken.FlowTokenBuilder aFlowToken() {
        return FlowToken.builder()
                .tokenHash(TOKEN_HASH)
                .expiresAt(Instant.now().plus(TIME_TO_LIVE));
    }

}
