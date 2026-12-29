package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support;

import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityResponseTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeResponseTestData;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilityResponseTestData {

    public static HealthFacilityResponse aResponse() {
        return new HealthFacilityResponse(
                ID,
                CommunityResponseTestData.aResponse().build(),
                HealthFacilityTypeResponseTestData.aResponse(),
                false,
                STATUS,
                TOTAL_LAND_AREA,
                BUILDING_FOOTPRINT,
                EXPANSION_AREA,
                TENURE,
                PROPERTY_STATUS,
                NOTES,
                HealthFacilityTestData.aPoint(LONGITUDE, LATITUDE));
    }

}
