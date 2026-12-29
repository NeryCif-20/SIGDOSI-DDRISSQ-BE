package com.ddrissq.sigdosi.iam.role.mapper;

import com.ddrissq.sigdosi.iam.permission.mapper.PermissionMapperImpl;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestData;
import com.ddrissq.sigdosi.iam.role.dto.RoleCreateRequest;
import com.ddrissq.sigdosi.iam.role.dto.RoleResponse;
import com.ddrissq.sigdosi.iam.role.dto.RoleUpdateRequest;
import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.support.RoleCreateRequestTestData;
import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import com.ddrissq.sigdosi.iam.role.support.RoleUpdateRequestTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

class RoleMapperTest {

    private final RoleMapper mapper = new RoleMapperImpl(new PermissionMapperImpl());

    @Test
    @DisplayName(value = "Mapea el DTO de creación capitalizando el nombre y sin permisos")
    void givenCreateRequest_whenToRole_thenCapitalizesNameAndIgnoresPermissions() {
        // Given
        RoleCreateRequest request = RoleCreateRequestTestData.aRequest()
                .name("  sample   role ")
                .permissions(List.of(ID))
                .build();
        // When
        Role role = mapper.toRole(request);
        // Then
        assertThat(role.getName()).isEqualTo("Sample Role");
        assertThat(role.getDescription()).isEqualTo(request.description());
        assertThat(role.getPermissions()).isEmpty();
    }

    @Test
    @DisplayName(value = "Mapea una entidad Role con sus permisos a su DTO de respuesta")
    void givenRoleEntity_whenToResponse_thenMapsAllFields() {
        // Given
        Permission permission = PermissionTestData.aPermission()
                .build();
        Role role = RoleTestData.aRole()
                .build();
        role.setId(ID);
        role.setPermissions(List.of(permission));
        // When
        RoleResponse response = mapper.toResponse(role);
        // Then
        assertThat(response.id()).isEqualTo(ID);
        assertThat(response.name()).isEqualTo(NAME);
        assertThat(response.description()).isEqualTo(DESCRIPTION);
        assertThat(response.permissions())
                .singleElement()
                .satisfies(mapped -> assertThat(mapped.module()).isEqualTo(permission.getModule()));
    }

    @Test
    @DisplayName(value = "Actualiza solo los campos presentes en el DTO de actualización")
    void givenPartialUpdateRequest_whenUpdateRole_thenKeepsOmittedFields() {
        // Given
        Role role = RoleTestData.aRole()
                .build();
        role.setPermissions(List.of(PermissionTestData.aPermission().build()));
        RoleUpdateRequest request = RoleUpdateRequestTestData.aRequest()
                .name(DIFFERENT_NAME.toLowerCase())
                .permissions(List.of())
                .build();
        // When
        mapper.updateRole(request, role);
        // Then
        assertThat(role.getName()).isEqualTo(DIFFERENT_NAME);
        assertThat(role.getDescription()).isEqualTo(DESCRIPTION);
        assertThat(role.getPermissions()).hasSize(1);
    }

    @Test
    @DisplayName(value = "Mapea una entidad Role nula a su DTO de respuesta")
    void givenNullRoleEntity_whenToResponse_thenReturnsNull() {
        // When
        RoleResponse response = mapper.toResponse(null);
        // Then
        assertThat(response).isNull();
    }

}
