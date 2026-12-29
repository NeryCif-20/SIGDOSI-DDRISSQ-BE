package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.controller;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.dto.HealthFacilityImageCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.dto.HealthFacilityImageResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.service.HealthFacilityImageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@RequestMapping(path = "/v1/health-facilities/{healthFacilityId}/images")
@RestController
public class HealthFacilityImageController {

    private final HealthFacilityImageService service;

    @PreAuthorize("hasAuthority('HEALTH_FACILITIES_READ')")
    @GetMapping
    public ResponseEntity<List<HealthFacilityImageResponse>> get(
            @PathVariable UUID healthFacilityId) {
        List<HealthFacilityImageResponse> response = service.get(healthFacilityId);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('FACILITY_IMAGES_CREATE')")
    @PostMapping
    public ResponseEntity<HealthFacilityImageResponse> create(
            @PathVariable UUID healthFacilityId,
            @ModelAttribute @Valid HealthFacilityImageCreateRequest request) {
        HealthFacilityImageResponse response = service.create(healthFacilityId, request);
        return  ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("hasAuthority('FACILITY_IMAGES_DELETE')")
    @DeleteMapping(path = "/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID healthFacilityId, @PathVariable UUID id ) {
        service.delete(healthFacilityId, id);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .build();
    }
}
