package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto;

import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.dto.BuildingElementResponse;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.dto.BuildingMaterialResponse;
import lombok.Builder;

import java.util.UUID;

@Builder
public record FacilityElementResponse(
        UUID id,
        BuildingElementResponse buildingElement,
        BuildingMaterialResponse buildingMaterial
) {
}
