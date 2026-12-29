package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.controller;

import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanCreateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanResponse;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanSearchRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanUpdateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.service.PlanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@RequestMapping(path = "/v1/health-facilities/{healthFacilityId}/plans")
@RestController
public class PlanController {

    private final PlanService service;

    @PreAuthorize("hasAuthority('PLANS_CREATE')")
    @PostMapping
    public ResponseEntity<PlanResponse> create(
            @PathVariable UUID healthFacilityId,
            @ModelAttribute @Valid PlanCreateRequest request) {
        PlanResponse response = service.create(healthFacilityId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("hasAuthority('PLANS_UPDATE')")
    @PatchMapping(path = "/{id}")
    public ResponseEntity<PlanResponse> update(
            @PathVariable UUID healthFacilityId,
            @PathVariable UUID id,
            @ModelAttribute @Valid PlanUpdateRequest request) {
        PlanResponse response = service.update(healthFacilityId, id, request);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(response);
    }

    @PreAuthorize("hasAuthority('PLANS_DELETE')")
    @DeleteMapping(path = "/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID healthFacilityId,
            @PathVariable UUID id) {
        service.delete(healthFacilityId, id);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .build();
    }

    @PreAuthorize("hasAuthority('PLANS_READ')")
    @GetMapping
    public ResponseEntity<List<PlanResponse>> getAll(
            @PathVariable UUID healthFacilityId,
            PlanSearchRequest request) {
        List<PlanResponse> response = service.getAll(healthFacilityId, request);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

}
