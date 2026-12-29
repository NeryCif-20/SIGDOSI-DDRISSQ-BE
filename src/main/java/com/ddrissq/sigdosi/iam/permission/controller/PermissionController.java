package com.ddrissq.sigdosi.iam.permission.controller;

import com.ddrissq.sigdosi.iam.permission.dto.PermissionResponse;
import com.ddrissq.sigdosi.iam.permission.dto.PermissionSearchRequest;
import com.ddrissq.sigdosi.iam.permission.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RequiredArgsConstructor
@RequestMapping(path = "/v1/permissions")
@RestController
public class PermissionController {

    private final PermissionService service;

    @PreAuthorize("hasAuthority('PERMISSIONS_READ')")
    @GetMapping(path = "/{id}")
    public ResponseEntity<PermissionResponse> get(
            @PathVariable UUID id) {
        PermissionResponse response = service.get(id);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PreAuthorize("hasAnyAuthority('PERMISSIONS_READ', 'ROLES_READ', 'ROLES_CREATE', 'ROLES_UPDATE')")
    @GetMapping
    public ResponseEntity<Page<PermissionResponse>> getAll(
            PermissionSearchRequest request,
            Pageable pageable) {
        Page<PermissionResponse> response = service.getAll(request, pageable);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

}
