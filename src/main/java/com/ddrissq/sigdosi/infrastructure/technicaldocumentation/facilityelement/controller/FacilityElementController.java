package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.controller;

import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementCreateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementResponse;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementSearchRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementUpdateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.service.FacilityElementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@RequestMapping(path = "/v1/health-facilities/{healthFacilityId}/facility-elements")
@RestController
public class FacilityElementController {

    private final FacilityElementService service;

    @PreAuthorize("hasAuthority('FACILITY_ELEMENTS_READ')")
    @GetMapping
    public ResponseEntity<List<FacilityElementResponse>> get(
            @PathVariable UUID healthFacilityId, FacilityElementSearchRequest request) {
        List<FacilityElementResponse> response = service.get(healthFacilityId, request);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('FACILITY_ELEMENTS_CREATE')")
    @PostMapping
    public ResponseEntity<FacilityElementResponse> create(
            @PathVariable UUID healthFacilityId,
            @RequestBody @Valid FacilityElementCreateRequest request) {
        FacilityElementResponse response = service.create(healthFacilityId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("hasAuthority('FACILITY_ELEMENTS_UPDATE')")
    @PatchMapping(path = "/{id}")
    public ResponseEntity<FacilityElementResponse> update(
            @PathVariable UUID healthFacilityId,
            @PathVariable UUID id,
            @RequestBody @Valid FacilityElementUpdateRequest request) {
        FacilityElementResponse response = service.update(healthFacilityId, id, request);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('FACILITY_ELEMENTS_DELETE')")
    @DeleteMapping(path = "/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID healthFacilityId,
            @PathVariable UUID id) {
        service.delete(healthFacilityId, id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT)
                .build();
    }

}
