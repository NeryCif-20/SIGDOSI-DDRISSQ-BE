package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants.CODE;
import static com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants.NAME;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilityTypeTestData {

    public static HealthFacilityType.HealthFacilityTypeBuilder aType() {
        return HealthFacilityType.builder()
                .code(CODE)
                .name(NAME);
    }

}
