package com.ddrissq.sigdosi.infrastructure.request.dto;

import com.ddrissq.sigdosi.common.dto.Range;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Builder
public record RequestFiltersResponse(
        Range<BigDecimal> aproximateCost,
        Range<Short> roomsToExpand,
        Range<LocalDate> requestedDate
) {
}
