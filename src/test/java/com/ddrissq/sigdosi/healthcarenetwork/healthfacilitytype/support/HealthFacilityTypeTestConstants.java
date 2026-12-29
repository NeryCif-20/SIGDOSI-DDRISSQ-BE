package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilityTypeTestConstants {

    public static final UUID ID = UUID.fromString("77777777-7777-7777-7777-777777777777");
    public static final UUID DIFFERENT_ID = UUID.fromString("88888888-8888-8888-8888-888888888888");
    public static final String CODE = "SMP";
    public static final String DIFFERENT_CODE = "EXM";
    public static final String NAME = "Sample Type";
    public static final String DIFFERENT_NAME = "Example Type";

}
