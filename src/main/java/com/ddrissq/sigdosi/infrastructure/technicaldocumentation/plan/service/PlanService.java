package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.service;

import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanCreateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanResponse;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanSearchRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanUpdateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.model.Plan;

import java.util.List;
import java.util.UUID;

public interface PlanService {

    PlanResponse create(UUID healthFacilityId, PlanCreateRequest request);
    PlanResponse update(UUID healthFacilityId, UUID id, PlanUpdateRequest request);
    void delete(UUID healthFacilityId, UUID id);
    List<PlanResponse> getAll(UUID healthFacilityId, PlanSearchRequest request);
    Plan getByIdOrThrow(UUID healthFacilityId, UUID id);

}
