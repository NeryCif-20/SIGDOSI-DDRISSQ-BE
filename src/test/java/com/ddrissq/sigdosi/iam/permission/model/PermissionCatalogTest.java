package com.ddrissq.sigdosi.iam.permission.model;

import com.ddrissq.sigdosi.iam.permission.support.PermissionTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionCatalogTest {

    @Test
    @DisplayName(value = "El catálogo define 59 autoridades y una sola para el módulo de permisos")
    void givenCatalog_whenReadAuthorities_thenContainsTheExpectedPermissions() {
        // When + Then
        assertThat(PermissionCatalog.AUTHORITIES).hasSize(59);
        assertThat(PermissionCatalog.AUTHORITIES)
                .filteredOn(authority -> authority.startsWith("PERMISSIONS_"))
                .containsExactly("PERMISSIONS_READ");
    }

    @Test
    @DisplayName(value = "Reconoce solo los permisos que pertenecen al catálogo")
    void givenPermissions_whenContains_thenReturnsTrueOnlyForCatalogPermissions() {
        // Given
        Permission catalogPermission = PermissionTestData.aPermission()
                .module("USERS")
                .action(PermissionAction.READ)
                .build();
        Permission customPermission = PermissionTestData.aPermission()
                .build();
        // When + Then
        assertThat(PermissionCatalog.contains(catalogPermission)).isTrue();
        assertThat(PermissionCatalog.contains(customPermission)).isFalse();
    }

}
