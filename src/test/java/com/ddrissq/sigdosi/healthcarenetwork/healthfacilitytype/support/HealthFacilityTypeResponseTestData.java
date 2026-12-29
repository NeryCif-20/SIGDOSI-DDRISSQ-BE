package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeResponse;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilityTypeResponseTestData {

    public static HealthFacilityTypeResponse aResponse() {
        return new HealthFacilityTypeResponse(ID, CODE, NAME);
    }

}
