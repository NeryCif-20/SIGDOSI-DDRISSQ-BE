package com.ddrissq.sigdosi.healthcarenetwork.dms.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DmsTestConstants {

    public static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    public static final UUID DIFFERENT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    public static final String NAME = "Sample Dms";
    public static final String DIFFERENT_NAME = "Example Dms";

}
