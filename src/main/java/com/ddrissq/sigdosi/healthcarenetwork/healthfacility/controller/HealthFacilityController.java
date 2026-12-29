package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.controller;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.*;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.service.HealthFacilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RequiredArgsConstructor
@RequestMapping(path = "/v1/health-facilities")
@RestController
public class HealthFacilityController {

    private final HealthFacilityService service;

    @PreAuthorize("hasAuthority('HEALTH_FACILITIES_READ')")
    @GetMapping(path = "filters")
    public ResponseEntity<HealthFacilityFiltersResponse> getFilters() {
        HealthFacilityFiltersResponse response = service.getFilters();
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('HEALTH_FACILITIES_READ')")
    @GetMapping(path = "/{id}")
    public ResponseEntity<HealthFacilityResponse> get(
            @PathVariable UUID id) {
        HealthFacilityResponse response = service.get(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('HEALTH_FACILITIES_CREATE')")
    @PostMapping
    public ResponseEntity<HealthFacilityResponse> create(
            @RequestBody @Valid HealthFacilityCreateRequest request) {
        HealthFacilityResponse response = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("hasAuthority('HEALTH_FACILITIES_UPDATE')")
    @PatchMapping(path = "/{id}")
    public ResponseEntity<HealthFacilityResponse> update(
            @PathVariable UUID id,
            @RequestBody @Valid HealthFacilityUpdateRequest request) {
        HealthFacilityResponse response = service.update(id, request);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAnyAuthority('HEALTH_FACILITIES_READ', 'REQUESTS_READ', "
            + "'REQUESTS_CREATE')")
    @GetMapping
    public ResponseEntity<Page<HealthFacilityResponse>> getAll(
            @Valid HealthFacilitySearchRequest request,
            Pageable pageable) {
        Page<HealthFacilityResponse> response = service.getAll(request, pageable);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

}
