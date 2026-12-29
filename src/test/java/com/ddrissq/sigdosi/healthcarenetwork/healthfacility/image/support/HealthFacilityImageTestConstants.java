package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilityImageTestConstants {

    public static final UUID ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    public static final UUID FACILITY_ID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    public static final UUID DIFFERENT_FACILITY_ID = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
    public static final String PATH = "HEALTH_FACILITIES/" + FACILITY_ID + "/sample.png";
    public static final String DIFFERENT_PATH = "HEALTH_FACILITIES/" + FACILITY_ID + "/example.png";
    public static final int MAX_BYTES = 5 * 1024 * 1024;

}
