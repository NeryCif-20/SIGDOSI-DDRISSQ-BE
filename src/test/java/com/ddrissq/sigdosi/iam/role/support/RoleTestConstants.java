package com.ddrissq.sigdosi.iam.role.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RoleTestConstants {

    public static final UUID ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    public static final UUID DIFFERENT_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    public static final String NAME = "Samples";
    public static final String DIFFERENT_NAME = "Examples";
    public static final String DESCRIPTION = "Sample description";

}
