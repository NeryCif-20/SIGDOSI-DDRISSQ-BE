package com.ddrissq.sigdosi.iam.role.controller;

import com.ddrissq.sigdosi.iam.role.dto.RoleCreateRequest;
import com.ddrissq.sigdosi.iam.role.dto.RoleResponse;
import com.ddrissq.sigdosi.iam.role.dto.RoleSearchRequest;
import com.ddrissq.sigdosi.iam.role.dto.RoleUpdateRequest;
import com.ddrissq.sigdosi.iam.role.service.RoleService;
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
@RequestMapping(path = "/v1/roles")
@RestController
public class RoleController {

    private final RoleService service;

    @PreAuthorize("hasAuthority('ROLES_READ')")
    @GetMapping(path = "/{id}")
    public ResponseEntity<RoleResponse> get(
            @PathVariable UUID id) {
        RoleResponse response = service.get(id);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PreAuthorize("hasAuthority('ROLES_CREATE')")
    @PostMapping
    public ResponseEntity<RoleResponse> create(
            @RequestBody @Valid RoleCreateRequest request) {
        RoleResponse response = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PreAuthorize("hasAuthority('ROLES_UPDATE')")
    @PatchMapping(path = "/{id}")
    public ResponseEntity<RoleResponse> update(
            @PathVariable UUID id,
            @RequestBody @Valid RoleUpdateRequest request) {
        RoleResponse response = service.update(id, request);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PreAuthorize("hasAuthority('ROLES_DELETE')")
    @DeleteMapping(path = "/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @PreAuthorize("hasAnyAuthority('ROLES_READ', 'USERS_READ', 'USERS_CREATE', 'USERS_UPDATE')")
    @GetMapping
    public ResponseEntity<Page<RoleResponse>> getAll(
            RoleSearchRequest request,
            Pageable pageable) {
        Page<RoleResponse> response = service.getAll(request, pageable);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

}
