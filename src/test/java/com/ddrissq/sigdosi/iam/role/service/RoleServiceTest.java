package com.ddrissq.sigdosi.iam.role.service;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthorizationException;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.model.PermissionAction;
import com.ddrissq.sigdosi.iam.permission.service.PermissionService;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestConstants;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestData;
import com.ddrissq.sigdosi.iam.role.dto.RoleCreateRequest;
import com.ddrissq.sigdosi.iam.role.dto.RoleResponse;
import com.ddrissq.sigdosi.iam.role.dto.RoleSearchRequest;
import com.ddrissq.sigdosi.iam.role.dto.RoleUpdateRequest;
import com.ddrissq.sigdosi.iam.role.error.RoleErrorDescriptor;
import com.ddrissq.sigdosi.iam.role.mapper.RoleMapper;
import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.repository.RoleRepository;
import com.ddrissq.sigdosi.iam.role.support.*;
import com.ddrissq.sigdosi.iam.security.authorization.PrivilegePolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class RoleServiceTest {

    @Mock
    private RoleRepository repository;

    @Mock
    private RoleMapper mapper;

    @Mock
    private PermissionService permissionService;

    @Mock
    private PrivilegePolicy privilegePolicy;

    @InjectMocks
    private RoleServiceImpl service;

    @Test
    @DisplayName(value = "Devuelve la respuesta del rol cuando existe el id buscado")
    void givenExistingId_whenGet_thenReturnsRoleResponse() {
        // Given
        Role role = role();
        RoleResponse expectedResponse = RoleResponseTestData.aResponse()
                .build();
        given(repository.findById(ID)).willReturn(Optional.of(role));
        given(mapper.toResponse(role)).willReturn(expectedResponse);
        // When
        RoleResponse response = service.get(ID);
        // Then
        assertThat(response).isEqualTo(expectedResponse);
        verify(repository).findById(ID);
        verify(mapper).toResponse(role);
    }

    @Test
    @DisplayName(value = "Lanza ResourceNotFoundException cuando el rol no existe")
    void givenNonExistingId_whenGet_thenThrowsResourceNotFoundException() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.get(ID), ResourceNotFoundException.class, RoleErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Crea el rol con los permisos solicitados cuando el actor los posee")
    void givenCoveredPermissions_whenCreate_thenSavesRole() {
        // Given
        RoleCreateRequest request = RoleCreateRequestTestData.aRequest()
                .permissions(List.of(PermissionTestConstants.ID))
                .build();
        Role role = role();
        Permission permission = permission("DMS", PermissionAction.READ);
        RoleResponse expectedResponse = RoleResponseTestData.aResponse()
                .build();
        given(privilegePolicy.lockAndLoadActor("ROLES_CREATE")).willReturn(actor("DMS_READ"));
        given(mapper.toRole(request)).willReturn(role);
        given(permissionService.getAllById(request.permissions())).willReturn(List.of(permission));
        given(repository.save(role)).willReturn(role);
        given(mapper.toResponse(role)).willReturn(expectedResponse);
        // When
        RoleResponse response = service.create(request);
        // Then
        assertThat(response).isEqualTo(expectedResponse);
        assertThat(role.getPermissions()).containsExactly(permission);
        verify(privilegePolicy).lockAndLoadActor("ROLES_CREATE");
        verify(mapper).toRole(request);
        verify(permissionService).getAllById(request.permissions());
        verify(repository).save(role);
        verify(mapper).toResponse(role);
    }

    @Test
    @DisplayName(value = "Lanza ResourceAlreadyExistsException cuando el nombre ya existe")
    void givenDuplicateName_whenCreate_thenThrowsResourceAlreadyExistsException() {
        // Given
        RoleCreateRequest request = RoleCreateRequestTestData.aRequest()
                .build();
        given(privilegePolicy.lockAndLoadActor("ROLES_CREATE")).willReturn(actor());
        given(repository.existsByNameIgnoreCase(NAME)).willReturn(true);
        // When + Then
        assertError(() -> service.create(request),
                ResourceAlreadyExistsException.class, RoleErrorDescriptor.ALREADY_EXISTS);
        verify(repository).existsByNameIgnoreCase(NAME);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName(value = "Impide crear un rol con permisos que el actor no posee")
    void givenExceedingPermissions_whenCreate_thenThrowsAuthorizationException() {
        // Given
        RoleCreateRequest request = RoleCreateRequestTestData.aRequest()
                .permissions(List.of(PermissionTestConstants.ID))
                .build();
        given(privilegePolicy.lockAndLoadActor("ROLES_CREATE")).willReturn(actor());
        given(mapper.toRole(request)).willReturn(role());
        given(permissionService.getAllById(request.permissions()))
                .willReturn(List.of(permission("DMS", PermissionAction.READ)));
        // When + Then
        assertError(() -> service.create(request),
                AuthorizationException.class, IamErrorDescriptor.PRIVILEGE_EXCEEDED);
        verify(permissionService).getAllById(request.permissions());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName(value = "Impide actualizar el rol propio del actor")
    void givenOwnRole_whenUpdate_thenThrowsSelfModification() {
        // Given
        RoleUpdateRequest request = RoleUpdateRequestTestData.aRequest()
                .build();
        given(privilegePolicy.lockAndLoadActor("ROLES_UPDATE")).willReturn(actor());
        Role role = role();
        role.setId(DIFFERENT_ID);
        given(repository.findById(DIFFERENT_ID)).willReturn(Optional.of(role));
        // When + Then
        assertError(() -> service.update(DIFFERENT_ID, request),
                AuthorizationException.class, IamErrorDescriptor.SELF_MODIFICATION_FORBIDDEN);
        verify(repository).findById(DIFFERENT_ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Conserva los permisos cuando la lista se omite")
    void givenOmittedPermissions_whenUpdate_thenKeepsPermissions() {
        // Given
        RoleUpdateRequest request = RoleUpdateRequestTestData.aRequest()
                .build();
        Permission permission = permission("DMS", PermissionAction.READ);
        Role role = role(permission);
        given(privilegePolicy.lockAndLoadActor("ROLES_UPDATE")).willReturn(actor("DMS_READ"));
        given(repository.findById(ID)).willReturn(Optional.of(role));
        // When
        service.update(ID, request);
        // Then
        assertThat(role.getPermissions()).containsExactly(permission);
        verify(repository).findById(ID);
        verifyNoInteractions(permissionService);
    }

    @Test
    @DisplayName(value = "Elimina todos los permisos cuando la lista está vacía")
    void givenEmptyPermissions_whenUpdate_thenRemovesPermissions() {
        // Given
        RoleUpdateRequest request = RoleUpdateRequestTestData.aRequest()
                .permissions(List.of())
                .build();
        Role role = role(permission("DMS", PermissionAction.READ));
        given(privilegePolicy.lockAndLoadActor("ROLES_UPDATE")).willReturn(actor("DMS_READ", "RISS_READ"));
        given(repository.findById(ID)).willReturn(Optional.of(role));
        given(permissionService.getAllById(List.of())).willReturn(List.of());
        // When
        service.update(ID, request);
        // Then
        assertThat(role.getPermissions()).isEmpty();
        verify(repository).findById(ID);
        verify(permissionService).getAllById(List.of());
    }

    @Test
    @DisplayName(value = "Impide cambiar los permisos de un rol equivalente que tiene usuarios")
    void givenEquivalentRoleWithUsers_whenUpdatePermissions_thenThrowsPeerModification() {
        // Given
        RoleUpdateRequest request = RoleUpdateRequestTestData.aRequest()
                .permissions(List.of())
                .build();
        Role role = role(permission("DMS", PermissionAction.READ));
        given(privilegePolicy.lockAndLoadActor("ROLES_UPDATE")).willReturn(actor("DMS_READ"));
        given(repository.findById(ID)).willReturn(Optional.of(role));
        given(repository.existsUsersByRoleId(ID)).willReturn(true);
        given(permissionService.getAllById(List.of())).willReturn(List.of());
        // When + Then
        assertError(() -> service.update(ID, request),
                AuthorizationException.class, IamErrorDescriptor.PEER_MODIFICATION_FORBIDDEN);
        verify(repository).findById(ID);
        verify(repository).existsUsersByRoleId(ID);
    }

    @Test
    @DisplayName(value = "Elimina un rol sin usuarios que el actor puede administrar")
    void givenUnusedRole_whenDelete_thenDeletesRole() {
        // Given
        Role role = role();
        given(privilegePolicy.lockAndLoadActor("ROLES_DELETE")).willReturn(actor());
        given(repository.findById(ID)).willReturn(Optional.of(role));
        // When
        service.delete(ID);
        // Then
        verify(privilegePolicy).lockAndLoadActor("ROLES_DELETE");
        verify(repository).findById(ID);
        verify(repository).delete(role);
    }

    @Test
    @DisplayName(value = "Impide eliminar un rol que tiene usuarios")
    void givenRoleWithUsers_whenDelete_thenThrowsBusinessRuleException() {
        // Given
        given(privilegePolicy.lockAndLoadActor("ROLES_DELETE")).willReturn(actor());
        given(repository.findById(ID)).willReturn(Optional.of(role()));
        given(repository.existsUsersByRoleId(ID)).willReturn(true);
        // When + Then
        assertError(() -> service.delete(ID),
                BusinessRuleException.class, RoleErrorDescriptor.DELETE_FORBIDDEN);
        verify(repository).existsUsersByRoleId(ID);
        verify(repository, never()).delete(any(Role.class));
    }

    @Test
    @DisplayName(value = "Devuelve una página de respuestas cuando existen roles que coinciden con los filtros")
    void givenValidPageableAndSearchRequest_whenGetAll_thenReturnsPageOfRoleResponses() {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        RoleSearchRequest request = RoleSearchRequestTestData.aRoleSearchRequest()
                .build();
        Role role = role();
        RoleResponse expectedResponse = RoleResponseTestData.aResponse()
                .build();
        Page<Role> expectedPage = new PageImpl<>(List.of(role), pageable, 1);
        given(repository.findAll(
                ArgumentMatchers.<Specification<Role>>any(), eq(pageable))).willReturn(expectedPage);
        given(mapper.toResponse(role)).willReturn(expectedResponse);
        // When
        Page<RoleResponse> response = service.getAll(request, pageable);
        // Then
        assertThat(response.getContent()).containsExactly(expectedResponse);
        verify(repository).findAll(ArgumentMatchers.<Specification<Role>>any(), eq(pageable));
        verify(mapper).toResponse(role);
    }

    private Role role(Permission... permissions) {
        Role role = RoleTestData.aRole()
                .build();
        role.setId(ID);
        role.setPermissions(List.of(permissions));
        return role;
    }

    private Permission permission(String module, PermissionAction action) {
        return PermissionTestData.aPermission()
                .module(module)
                .action(action)
                .build();
    }

    private PrivilegePolicy.Actor actor(String... authorities) {
        return new PrivilegePolicy.Actor(DIFFERENT_ID, DIFFERENT_ID, Set.of(authorities));
    }

    private void assertError(
            Runnable action,
            Class<? extends BaseException> type,
            ErrorDescriptor descriptor) {
        assertThatThrownBy(action::run)
                .isInstanceOf(type)
                .hasMessage(descriptor.messageKey())
                .hasFieldOrPropertyWithValue("title", descriptor.titleKey())
                .hasFieldOrPropertyWithValue("code", descriptor.code());
    }

}
