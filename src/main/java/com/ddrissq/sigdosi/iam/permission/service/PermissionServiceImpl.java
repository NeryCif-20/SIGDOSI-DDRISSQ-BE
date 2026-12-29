package com.ddrissq.sigdosi.iam.permission.service;

import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.iam.permission.dto.PermissionResponse;
import com.ddrissq.sigdosi.iam.permission.dto.PermissionSearchRequest;
import com.ddrissq.sigdosi.iam.permission.error.PermissionErrorDescriptor;
import com.ddrissq.sigdosi.iam.permission.mapper.PermissionMapper;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.repository.PermissionRepository;
import com.ddrissq.sigdosi.iam.permission.specification.PermissionSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class PermissionServiceImpl implements PermissionService {

    private final PermissionRepository repository;
    private final PermissionMapper mapper;

    @Override
    public PermissionResponse get(UUID id) {
        Permission permission = getByIdOrThrow(id);
        return mapper.toResponse(permission);
    }

    @Override
    public Page<PermissionResponse> getAll(PermissionSearchRequest request, Pageable pageable) {
        Specification<Permission> spec = Specification.allOf(
                PermissionSpecification.hasModule(request.search()),
                PermissionSpecification.hasAction(request.actions()));
        return repository.findAll(spec, pageable)
                .map(mapper::toResponse);
    }

    @Override
    public Permission getByIdOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        PermissionErrorDescriptor.NOT_FOUND));
    }

    @Override
    public List<Permission> getAllById(List<UUID> ids) {
        List<Permission> permissions = repository.findAllById(ids);
        return List.copyOf(permissions);
    }

}
