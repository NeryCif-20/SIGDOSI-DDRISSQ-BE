package com.ddrissq.sigdosi.healthcarenetwork.community.controller;

import com.ddrissq.sigdosi.healthcarenetwork.community.dto.*;
import com.ddrissq.sigdosi.healthcarenetwork.community.service.CommunityService;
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
@RequestMapping(path = "/v1/communities")
@RestController
public class CommunityControler {

    private final CommunityService service;

    @PreAuthorize("hasAuthority('COMMUNITIES_READ')")
    @GetMapping(path = "/filters")
    public ResponseEntity<CommunityFiltersResponse> getFilters() {
        CommunityFiltersResponse response = service.getFilters();
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('COMMUNITIES_READ')")
    @GetMapping(path = "/{id}")
    public ResponseEntity<CommunityResponse> get(
            @PathVariable UUID id) {
        CommunityResponse response = service.get(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('COMMUNITIES_CREATE')")
    @PostMapping
    public ResponseEntity<CommunityResponse> create(
            @RequestBody @Valid CommunityCreateRequest request) {
        CommunityResponse response = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("hasAuthority('COMMUNITIES_UPDATE')")
    @PatchMapping(path = "/{id}")
    public ResponseEntity<CommunityResponse> udpate(
            @PathVariable UUID id,
            @RequestBody @Valid CommunityUpdateRequest request) {
        CommunityResponse response = service.update(id, request);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAnyAuthority('COMMUNITIES_READ', 'HEALTH_FACILITIES_READ', "
            + "'HEALTH_FACILITIES_CREATE', 'HEALTH_FACILITIES_UPDATE', 'REQUESTS_READ')")
    @GetMapping
    public ResponseEntity<Page<CommunityResponse>> getAll(
            @Valid CommunitySearchRequest request,
            Pageable pageable) {
        Page<CommunityResponse> response = service.getAll(request, pageable);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

}
