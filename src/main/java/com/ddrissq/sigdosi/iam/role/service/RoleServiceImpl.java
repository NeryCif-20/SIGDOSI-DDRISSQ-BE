package com.ddrissq.sigdosi.iam.role.service;

import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.util.ValueResolver;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthorizationException;
import com.ddrissq.sigdosi.iam.security.authorization.PrivilegePolicy;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.service.PermissionService;
import com.ddrissq.sigdosi.iam.role.dto.RoleCreateRequest;
import com.ddrissq.sigdosi.iam.role.dto.RoleResponse;
import com.ddrissq.sigdosi.iam.role.dto.RoleSearchRequest;
import com.ddrissq.sigdosi.iam.role.dto.RoleUpdateRequest;
import com.ddrissq.sigdosi.iam.role.error.RoleErrorDescriptor;
import com.ddrissq.sigdosi.iam.role.mapper.RoleMapper;
import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.repository.RoleRepository;
import com.ddrissq.sigdosi.iam.role.specification.RoleSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class RoleServiceImpl implements RoleService{

    private final RoleRepository repository;
    private final RoleMapper mapper;
    private final PermissionService permissionService;
    private final PrivilegePolicy privilegePolicy;

    @Override
    public RoleResponse get(UUID id) {
        Role role = getByIdOrThrow(id);
        return mapper.toResponse(role);
    }

    @Override
    public RoleResponse create(RoleCreateRequest request) {
        PrivilegePolicy.Actor actor = privilegePolicy.lockAndLoadActor("ROLES_CREATE");
        validateUniqueName(request.name());
        Role role = mapper.toRole(request);
        updatePermissions(request.permissions(), role);
        actor.requireCovers(role);
        Role savedRole = repository.save(role);
        return mapper.toResponse(savedRole);
    }

    @Override
    public RoleResponse update(UUID id, RoleUpdateRequest request) {
        PrivilegePolicy.Actor actor = privilegePolicy.lockAndLoadActor("ROLES_UPDATE");
        Role role = getByIdOrThrow(id);
        requireManageable(actor, role);
        String name = ValueResolver.resolve(
                request.name(), role.getName());
        validateUniqueName(name, id);
        boolean assignedToPeers = actor.isEquivalentTo(role) && repository.existsUsersByRoleId(id);
        Set<Permission> previousPermissions = role.getPermissions();
        mapper.updateRole(request, role);
        updatePermissions(request.permissions(), role);
        if (assignedToPeers && !role.getPermissions().equals(previousPermissions)) {
            throw new AuthorizationException(IamErrorDescriptor.PEER_MODIFICATION_FORBIDDEN);
        }
        actor.requireCovers(role);
        return mapper.toResponse(role);
    }

    @Override
    public void delete(UUID id) {
        PrivilegePolicy.Actor actor = privilegePolicy.lockAndLoadActor("ROLES_DELETE");
        Role role = getByIdOrThrow(id);
        requireManageable(actor, role);
        if (repository.existsUsersByRoleId(id)) {
            throw new BusinessRuleException(RoleErrorDescriptor.DELETE_FORBIDDEN);
        }
        repository.delete(role);
    }

    @Override
    public Page<RoleResponse> getAll(RoleSearchRequest request, Pageable pageable) {
        Specification<Role> spec = Specification.allOf(
                Specification.anyOf(
                        RoleSpecification.hasName(request.search())),
                RoleSpecification.hasPermissions(request.permissions()));
        return repository.findAll(spec, pageable)
                .map(mapper::toResponse);
    }

    @Override
    public Role getByIdOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        RoleErrorDescriptor.NOT_FOUND));
    }

    private void requireManageable(PrivilegePolicy.Actor actor, Role role) {
        if (actor.roleId().equals(role.getId())) {
            throw new AuthorizationException(IamErrorDescriptor.SELF_MODIFICATION_FORBIDDEN);
        }
        actor.requireCovers(role);
    }

    private void validateUniqueName(String name) {
        validateUniqueName(name, null);
    }

    private void validateUniqueName(String name, UUID id) {
        boolean exists = id == null
                ? repository.existsByNameIgnoreCase(name.trim())
                : repository.existsByNameIgnoreCaseAndIdNot(name.trim(), id);
        if (exists) {
            throw new ResourceAlreadyExistsException(
                    RoleErrorDescriptor.ALREADY_EXISTS);
        }
    }

    private void updatePermissions(List<UUID> ids, Role role) {
        if (ids != null) {
            role.setPermissions(permissionService.getAllById(ids));
        }
    }

}
