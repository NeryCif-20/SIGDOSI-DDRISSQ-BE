package com.ddrissq.sigdosi.infrastructure.request.controller;

import com.ddrissq.sigdosi.infrastructure.request.dto.*;
import com.ddrissq.sigdosi.infrastructure.request.service.RequestService;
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
@RequestMapping(path = "/v1/requests")
@RestController
public class RequestController {

    private final RequestService service;

    @PreAuthorize("hasAuthority('REQUESTS_READ')")
    @GetMapping(path = "filters")
    public ResponseEntity<RequestFiltersResponse> getFilters() {
        RequestFiltersResponse response = service.getFilters();
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('REQUESTS_READ')")
    @GetMapping(path = "/{id}")
    public ResponseEntity<RequestResponse> get(
            @PathVariable UUID id) {
        RequestResponse response = service.get(id);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('REQUESTS_CREATE')")
    @PostMapping
    public ResponseEntity<RequestResponse> create(
            @RequestBody @Valid RequestCreateRequest request) {
        RequestResponse response = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("hasAnyAuthority('REQUESTS_UPDATE', 'REQUEST_STATUS_UPDATE')")
    @PatchMapping(path = "/{id}")
    public ResponseEntity<RequestResponse> update(
            @PathVariable UUID id,
            @RequestBody @Valid RequestUpdateRequest request) {
        RequestResponse response = service.update(id, request);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

    @PreAuthorize("hasAuthority('REQUESTS_DELETE')")
    @DeleteMapping(path = "/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT)
                .build();
    }

    @PreAuthorize("hasAuthority('REQUESTS_READ')")
    @GetMapping
    public ResponseEntity<Page<RequestResponse>> getAll(
            @Valid RequestSearchRequest request, Pageable pageable) {
        Page<RequestResponse> response = service.getAll(request, pageable);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

}
