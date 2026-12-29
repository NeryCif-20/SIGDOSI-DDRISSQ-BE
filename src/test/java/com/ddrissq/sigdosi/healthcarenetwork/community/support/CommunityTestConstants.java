package com.ddrissq.sigdosi.healthcarenetwork.community.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CommunityTestConstants {

    public static final UUID ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    public static final UUID DIFFERENT_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");
    public static final String NAME = "Sample Community";
    public static final String DIFFERENT_NAME = "Example Community";
    public static final Short TERRITORY = 1;
    public static final Short DIFFERENT_TERRITORY = 2;
    public static final String SECTOR = "A";
    public static final String DIFFERENT_SECTOR = "B";
    public static final Long POPULATION = 100L;
    public static final Long DIFFERENT_POPULATION = 500L;

}
