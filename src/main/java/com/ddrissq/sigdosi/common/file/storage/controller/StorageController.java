package com.ddrissq.sigdosi.common.file.storage.controller;

import com.ddrissq.sigdosi.common.file.storage.dto.FileAccessRequest;
import com.ddrissq.sigdosi.common.file.storage.dto.FileAccessResponse;
import com.ddrissq.sigdosi.common.file.storage.model.FileDisposition;
import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
@RequestMapping(path = "/v1/files")
@RestController
public class StorageController {

    private final StorageService service;

    @PreAuthorize("@fileAccessPolicy.canAccess(#request.path(), authentication)")
    @PostMapping
    public ResponseEntity<FileAccessResponse> access(
            @RequestParam(defaultValue = "INLINE") FileDisposition disposition,
            @RequestBody @Valid FileAccessRequest request) {
        FileAccessResponse response = service.access(request, disposition);
        return ResponseEntity.status(HttpStatus.OK)
                .body(response);
    }

}
