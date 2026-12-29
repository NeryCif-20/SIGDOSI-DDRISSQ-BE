package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityStatus;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.PropertyStatus;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.PropertyTenure;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilityTestConstants {

    public static final UUID ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    public static final UUID DIFFERENT_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    public static final BigDecimal TOTAL_LAND_AREA = new BigDecimal("100.00");
    public static final BigDecimal BUILDING_FOOTPRINT = new BigDecimal("50.00");
    public static final BigDecimal EXPANSION_AREA = new BigDecimal("10.00");
    public static final HealthFacilityStatus STATUS = HealthFacilityStatus.ACTIVE;
    public static final HealthFacilityStatus DIFFERENT_STATUS = HealthFacilityStatus.INACTIVE;
    public static final PropertyTenure TENURE = PropertyTenure.OWN;
    public static final PropertyTenure DIFFERENT_TENURE = PropertyTenure.MUNICIPAL;
    public static final PropertyStatus PROPERTY_STATUS = PropertyStatus.REGISTERED;
    public static final PropertyStatus DIFFERENT_PROPERTY_STATUS = PropertyStatus.DONATED;
    public static final String NOTES = "<p>Sample <b>notes</b></p>";
    public static final double LONGITUDE = -90.5;
    public static final double LATITUDE = 14.6;

}
