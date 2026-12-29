package com.ddrissq.sigdosi.iam.permission.mapper;

import com.ddrissq.sigdosi.iam.permission.dto.PermissionResponse;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.ddrissq.sigdosi.iam.permission.support.PermissionTestConstants.ID;
import static org.assertj.core.api.Assertions.assertThat;

class PermissionMapperTest {

    private final PermissionMapper mapper = new PermissionMapperImpl();

    @Test
    @DisplayName(value = "Mapea una entidad Permission a su DTO de respuesta")
    void givenPermissionEntity_whenToResponse_thenMapsAllFields() {
        // Given
        Permission permission = PermissionTestData.aPermission()
                .build();
        permission.setId(ID);
        // When
        PermissionResponse response = mapper.toResponse(permission);
        // Then
        assertThat(response.id()).isEqualTo(permission.getId());
        assertThat(response.module()).isEqualTo(permission.getModule());
        assertThat(response.action()).isEqualTo(permission.getAction());
    }

    @Test
    @DisplayName(value = "Mapea una entidad Permission nula a su DTO de respuesta")
    void givenNullPermissionEntity_whenToResponse_thenReturnsNull() {
        // When
        PermissionResponse response = mapper.toResponse(null);
        // Then
        assertThat(response).isNull();
    }

}
