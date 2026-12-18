package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto;

import lombok.Builder;

import java.util.Set;
import java.util.UUID;

@Builder
public record FacilityElementSearchRequest(
        String search,
        Set<UUID> buildingMaterials
) {
}
