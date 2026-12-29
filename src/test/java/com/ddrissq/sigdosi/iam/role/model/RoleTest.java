package com.ddrissq.sigdosi.iam.role.model;

import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestData;
import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoleTest {

    @Test
    @DisplayName(value = "Devuelve una copia inmodificable de los permisos")
    void givenRoleWithPermissions_whenGetPermissions_thenReturnsUnmodifiableCopy() {
        // Given
        Permission permission = PermissionTestData.aPermission()
                .build();
        Role role = RoleTestData.aRole()
                .build();
        role.setPermissions(List.of(permission));
        // When
        Set<Permission> permissions = role.getPermissions();
        role.setPermissions(List.of());
        // Then
        assertThat(permissions).containsExactly(permission);
        assertThatThrownBy(permissions::clear)
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName(value = "Elimina todos los permisos cuando se asigna un valor nulo")
    void givenRoleWithPermissions_whenSetNullPermissions_thenRemovesThemAll() {
        // Given
        Role role = RoleTestData.aRole()
                .build();
        role.setPermissions(List.of(PermissionTestData.aPermission().build()));
        // When
        role.setPermissions(null);
        // Then
        assertThat(role.getPermissions()).isEmpty();
    }

}
