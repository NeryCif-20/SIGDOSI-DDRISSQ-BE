package com.ddrissq.sigdosi.infrastructure.request.model;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Builder
public record RequestRanges(
        BigDecimal minAproximateCost,
        BigDecimal maxAproximateCost,
        Short minRoomsToExpand,
        Short maxRoomsToExpand,
        LocalDate minRequestedDate,
        LocalDate maxRequestedDate
) {
}
