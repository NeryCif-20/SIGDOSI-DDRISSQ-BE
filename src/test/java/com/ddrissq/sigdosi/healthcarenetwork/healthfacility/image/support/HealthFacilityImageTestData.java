package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.model.HealthFacilityImage;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.HealthFacilityImageTestConstants.PATH;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilityImageTestData {

    public static HealthFacilityImage.HealthFacilityImageBuilder anImage() {
        return HealthFacilityImage.builder()
                .path(PATH);
    }

}
