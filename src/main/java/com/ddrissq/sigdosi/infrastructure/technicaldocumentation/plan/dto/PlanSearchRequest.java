package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto;

import lombok.Builder;

import java.util.Set;
import java.util.UUID;

@Builder
public record PlanSearchRequest(
        Set<UUID> types,
        Short version
) {
}
