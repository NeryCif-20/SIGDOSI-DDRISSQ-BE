package com.ddrissq.sigdosi.iam.auth.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AuthTestConstants {

    public static final String TOKEN = "sample-token";
    public static final String TOKEN_HASH = "sample-token-hash";
    public static final String DIFFERENT_TOKEN_HASH = "example-token-hash";
    public static final String ACCESS_TOKEN = "sample-access-token";
    public static final String REFRESH_TOKEN = "sample-refresh-token";
    public static final UUID FAMILY_ID = UUID.fromString("77777777-7777-7777-7777-777777777777");
    public static final Duration TIME_TO_LIVE = Duration.ofMinutes(10);

}
