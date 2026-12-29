package com.ddrissq.sigdosi.iam.permission.service;

import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.iam.permission.dto.PermissionResponse;
import com.ddrissq.sigdosi.iam.permission.dto.PermissionSearchRequest;
import com.ddrissq.sigdosi.iam.permission.error.PermissionErrorDescriptor;
import com.ddrissq.sigdosi.iam.permission.mapper.PermissionMapper;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.repository.PermissionRepository;
import com.ddrissq.sigdosi.iam.permission.support.*;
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
import java.util.UUID;

import static com.ddrissq.sigdosi.iam.permission.support.PermissionTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class PermissionServiceTest {

    @Mock
    private PermissionRepository repository;

    @Mock
    private PermissionMapper mapper;

    @InjectMocks
    private PermissionServiceImpl service;

    @Test
    @DisplayName(value = "Devuelve la respuesta del permiso cuando existe el id buscado")
    void givenExistingId_whenGet_thenReturnPermissionResponse() {
        // Given
        Permission permission = PermissionTestData.aPermission()
                .build();
        permission.setId(ID);
        PermissionResponse expectedResponse = PermissionResponseTestData.aResponse()
                .build();
        given(repository.findById(ID)).willReturn(Optional.of(permission));
        given(mapper.toResponse(permission)).willReturn(expectedResponse);
        // When
        PermissionResponse response = service.get(ID);
        // Then
        assertThat(response).isEqualTo(expectedResponse);
        verify(repository).findById(ID);
        verify(mapper).toResponse(permission);
    }

    @Test
    @DisplayName(value = "Lanza EntityNotFoundException cuando el permiso no existe")
    void givenNonExistingId_whenGet_thenThrowsEntityNotFoundException() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertThatThrownBy(() -> service.get(ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(PermissionErrorDescriptor.NOT_FOUND.messageKey())
                .hasFieldOrPropertyWithValue(
                        "title",
                        PermissionErrorDescriptor.NOT_FOUND.titleKey())
                .hasFieldOrPropertyWithValue(
                        "code",
                        PermissionErrorDescriptor.NOT_FOUND.code());
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Devuelve una página paginada de respuestas cuando existen permisos que coinciden con los filtros")
    void givenValidPageableAndSearchRequest_whenGetAll_thenReturnsPageOfPermissionResponses() {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        PermissionSearchRequest request = PermissionSearchRequestTestData.aPermissionSearchRequest()
                .build();
        Permission permission = PermissionTestData.aPermission()
                .build();
        permission.setId(ID);
        PermissionResponse expectedResponse = PermissionResponseTestData.aResponse()
                .build();
        Page<Permission> expectedPage = new PageImpl<>(List.of(permission), pageable, 1);
        given(repository.findAll(
                ArgumentMatchers.<Specification<Permission>>any(), eq(pageable))).willReturn(expectedPage);
        given(mapper.toResponse(permission)).willReturn(expectedResponse);
        // When
        Page<PermissionResponse> response = service.getAll(request, pageable);
        // Then
        assertThat(response.getContent()).containsExactly(expectedResponse);
        verify(repository).findAll(ArgumentMatchers.<Specification<Permission>>any(), eq(pageable));
        verify(mapper).toResponse(permission);
    }

    @Test
    @DisplayName(value = "Devuelve una página vacía cuando ningún permiso coincide con los filtros de búsqueda")
    void givenSearchRequestWithNoMatches_whenGetAll_thenReturnsEmptyPage() {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        PermissionSearchRequest request = PermissionSearchRequestTestData.aPermissionSearchRequest()
                .build();
        Page<Permission> expectedPage = Page.empty(pageable);
        given(repository.findAll(
                ArgumentMatchers.<Specification<Permission>>any(), eq(pageable))).willReturn(expectedPage);
        // When
        Page<PermissionResponse> response = service.getAll(request, pageable);
        // Then
        assertThat(response.getContent()).isEmpty();
        verify(repository).findAll(
                ArgumentMatchers.<Specification<Permission>>any(), eq(pageable));
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Devuelve la entidad Permission cuando existe el ID buscado")
    void givenExistingId_whenFindById_thenReturnsPermission() {
        // Given
        Permission expectedPermission = PermissionTestData.aPermission()
                .build();
        expectedPermission.setId(ID);
        given(repository.findById(ID)).willReturn(Optional.of(expectedPermission));
        // When
        Permission permission = service.getByIdOrThrow(ID);
        // Then
        assertThat(permission).isEqualTo(expectedPermission);
        verify(repository).findById(ID);
    }

    @Test
    @DisplayName(value = "Lanza EntityNotFoundException cuando el permiso no existe")
    void givenNonExistingId_whenFindById_thenThrowsEntityNotFoundException() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertThatThrownBy(() -> service.getByIdOrThrow(ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(PermissionErrorDescriptor.NOT_FOUND.messageKey())
                .hasFieldOrPropertyWithValue(
                        "title",
                        PermissionErrorDescriptor.NOT_FOUND.titleKey())
                .hasFieldOrPropertyWithValue(
                        "code",
                        PermissionErrorDescriptor.NOT_FOUND.code());
        verify(repository).findById(ID);
    }

    @Test
    @DisplayName(value = "Devuelve un conjunto inmodificable de permisos cuando existen los IDs proporcionados")
    void givenExistingIds_whenFindAllById_thenReturnsUnmodifiableSetOfPermissions() {
        // Given
        List<UUID> ids = List.of(ID, DIFFERENT_ID);
        Permission firstPermission = PermissionTestData.aPermission()
                .build();
        firstPermission.setId(ID);
        Permission secondPermission = PermissionTestData.aPermission()
                .build();
        secondPermission.setId(DIFFERENT_ID);
        given(repository.findAllById(ids)).willReturn(List.of(firstPermission, secondPermission));
        // When
        List<Permission> permissions = service.getAllById(ids);
        // Then
        assertThat(permissions).containsExactlyInAnyOrder(firstPermission, secondPermission);
        assertThatThrownBy(() -> permissions.add(firstPermission))
                .isInstanceOf(UnsupportedOperationException.class);
        verify(repository).findAllById(ids);
    }

    @Test
    @DisplayName(value = "Devuelve un conjunto vacío cuando no se encuentran coincidencias para los IDs")
    void givenNonExistingIds_whenFindAllById_thenReturnsEmptySet() {
        // Given
        List<UUID> ids = List.of(ID, DIFFERENT_ID);
        given(repository.findAllById(ids)).willReturn(List.of());
        // When
        List<Permission> permissions = service.getAllById(ids);
        // Then
        assertThat(permissions).isEmpty();
        verify(repository).findAllById(ids);
    }

}
