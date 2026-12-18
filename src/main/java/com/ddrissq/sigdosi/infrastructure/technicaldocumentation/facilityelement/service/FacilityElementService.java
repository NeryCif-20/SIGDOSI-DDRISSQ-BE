package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.service;

import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementCreateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementResponse;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementSearchRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementUpdateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.model.FacilityElement;

import java.util.List;
import java.util.UUID;

public interface FacilityElementService {

    List<FacilityElementResponse> get(UUID healthFacilityId, FacilityElementSearchRequest request);
    FacilityElementResponse create(UUID healthFacilityId, FacilityElementCreateRequest request);
    FacilityElementResponse update(UUID healthFacilityId, UUID id, FacilityElementUpdateRequest request);
    void delete(UUID healthFacilityId, UUID id);
    FacilityElement getByIdOrThrow(UUID healthFacilityId, UUID id);

}
