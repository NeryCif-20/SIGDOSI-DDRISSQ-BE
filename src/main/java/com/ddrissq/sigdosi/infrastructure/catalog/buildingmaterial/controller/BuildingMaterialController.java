package com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.controller;

import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.dto.BuildingMaterialCreateRequest;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.dto.BuildingMaterialResponse;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.dto.BuildingMaterialSearchRequest;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.dto.BuildingMaterialUpdateRequest;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.service.BuildingMaterialService;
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
@RequestMapping(path = "/v1/building-materials")
@RestController
public class BuildingMaterialController {

    private final BuildingMaterialService service;

    @PreAuthorize("hasAuthority('BUILDING_MATERIALS_READ')")
    @GetMapping(path = "/{id}")
    public ResponseEntity<BuildingMaterialResponse> get(
            @PathVariable UUID id) {
        BuildingMaterialResponse response = service.get(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('BUILDING_MATERIALS_CREATE')")
    @PostMapping
    public ResponseEntity<BuildingMaterialResponse> create(
            @RequestBody @Valid BuildingMaterialCreateRequest request) {
        BuildingMaterialResponse response = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("hasAuthority('BUILDING_MATERIALS_UPDATE')")
    @PatchMapping(path = "/{id}")
    public ResponseEntity<BuildingMaterialResponse> update(
            @PathVariable UUID id,
            @RequestBody @Valid BuildingMaterialUpdateRequest request) {
        BuildingMaterialResponse response = service.update(id, request);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAnyAuthority('BUILDING_MATERIALS_READ', 'FACILITY_ELEMENTS_READ', "
            + "'FACILITY_ELEMENTS_CREATE', 'FACILITY_ELEMENTS_UPDATE', "
            + "'REQUEST_ELEMENTS_CREATE', 'REQUEST_ELEMENTS_UPDATE')")
    @GetMapping
    public ResponseEntity<Page<BuildingMaterialResponse>> getAll(
            BuildingMaterialSearchRequest request,
            Pageable pageable) {
        Page<BuildingMaterialResponse> response = service.getAll(request, pageable);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

}
