package com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.controller;

import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.dto.BuildingElementCreateRequest;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.dto.BuildingElementResponse;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.dto.BuildingElementSearchRequest;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.dto.BuildingElementUpdateRequest;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.service.BuildingElementService;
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
@RequestMapping(path = "/v1/building-elements")
@RestController
public class BuildingElementController {

    private final BuildingElementService service;

    @PreAuthorize("hasAuthority('BUILDING_ELEMENTS_READ')")
    @GetMapping(path = "/{id}")
    public ResponseEntity<BuildingElementResponse> get(
            @PathVariable UUID id) {
        BuildingElementResponse response = service.get(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('BUILDING_ELEMENTS_CREATE')")
    @PostMapping
    public ResponseEntity<BuildingElementResponse> create(
            @RequestBody @Valid BuildingElementCreateRequest request) {
        BuildingElementResponse response = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("hasAuthority('BUILDING_ELEMENTS_UPDATE')")
    @PatchMapping(path = "/{id}")
    public ResponseEntity<BuildingElementResponse> update(
            @PathVariable UUID id,
            @RequestBody @Valid BuildingElementUpdateRequest request) {
        BuildingElementResponse response = service.update(id, request);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAnyAuthority('BUILDING_ELEMENTS_READ', "
            + "'FACILITY_ELEMENTS_CREATE', 'FACILITY_ELEMENTS_UPDATE', "
            + "'REQUEST_ELEMENTS_CREATE', 'REQUEST_ELEMENTS_UPDATE')")
    @GetMapping
    public ResponseEntity<Page<BuildingElementResponse>> getAll(
            BuildingElementSearchRequest request, Pageable pageable) {
        Page<BuildingElementResponse> response = service.getAll(request, pageable);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

}
