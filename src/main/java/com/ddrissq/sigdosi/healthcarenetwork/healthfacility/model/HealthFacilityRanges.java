package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record HealthFacilityRanges(
        BigDecimal minTotalLandArea,
        BigDecimal maxTotalLandArea,
        BigDecimal minBuildingFootprint,
        BigDecimal maxBuildingFootprint,
        BigDecimal minAvailableExpansionArea,
        BigDecimal maxAvailableExpansionArea
) {
}
