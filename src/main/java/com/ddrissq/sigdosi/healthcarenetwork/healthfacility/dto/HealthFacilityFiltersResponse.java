package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto;

import com.ddrissq.sigdosi.common.dto.Range;
import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record HealthFacilityFiltersResponse(
        Range<BigDecimal> totalLandArea,
        Range<BigDecimal> buildingFootprint,
        Range<BigDecimal> availableExpansionArea
) {
}
