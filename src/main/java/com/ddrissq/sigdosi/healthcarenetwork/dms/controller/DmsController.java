package com.ddrissq.sigdosi.healthcarenetwork.dms.controller;

import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsResponse;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsSearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.service.DmsService;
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
@RequestMapping(path = "/v1/dms")
@RestController
public class DmsController {

    private final DmsService service;

    @PreAuthorize("hasAuthority('DMS_READ')")
    @GetMapping(path = "/{id}")
    public ResponseEntity<DmsResponse> get(
            @PathVariable UUID id) {
        DmsResponse response = service.get(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('DMS_CREATE')")
    @PostMapping
    public ResponseEntity<DmsResponse> create(
            @RequestBody @Valid DmsCreateRequest request) {
        DmsResponse response = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("hasAuthority('DMS_UPDATE')")
    @PatchMapping(path = "/{id}")
    public ResponseEntity<DmsResponse> patch(
            @PathVariable UUID id,
            @RequestBody @Valid DmsUpdateRequest request) {
        DmsResponse response = service.update(id, request);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAnyAuthority('DMS_READ', 'RISS_READ', 'RISS_CREATE', 'RISS_UPDATE', "
            + "'COMMUNITIES_READ', 'HEALTH_FACILITIES_READ', 'REQUESTS_READ')")
    @GetMapping
    public ResponseEntity<Page<DmsResponse>> getAll(
            DmsSearchRequest request,
            Pageable pageable) {
        Page<DmsResponse> response = service.getAll(request, pageable);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

}
