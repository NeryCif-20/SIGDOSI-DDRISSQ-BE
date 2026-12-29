package com.ddrissq.sigdosi.iam.role.specification;

import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.repository.PermissionRepository;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestConstants;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestData;
import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.repository.RoleRepository;
import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class RoleSpecificationTest {

    private final RoleRepository repository;
    private final PermissionRepository permissionRepository;

    @BeforeEach
    void removeSeededRoles() {
        repository.deleteAll();
        repository.flush();
    }

    @Test
    @DisplayName(value = "Filtra por nombre ignorando mayúsculas y espacios")
    void givenNameWithSpacesAndUpperCase_whenFindAll_thenReturnsMatchingRoles() {
        // Given
        Role expectedRole = repository.save(RoleTestData.aRole().build());
        repository.save(RoleTestData.aRole().name(DIFFERENT_NAME).build());
        // When
        List<Role> roles = repository.findAll(RoleSpecification.hasName(" " + NAME.toUpperCase() + " "));
        // Then
        assertThat(roles).containsExactly(expectedRole);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    @DisplayName(value = "Devuelve todos los roles cuando el filtro de nombre es nulo o blanco")
    void givenNullOrBlankName_whenFindAll_thenReturnsAllRoles(String name) {
        // Given
        Role role = repository.save(RoleTestData.aRole().build());
        // When
        List<Role> roles = repository.findAll(RoleSpecification.hasName(name));
        // Then
        assertThat(roles).containsExactly(role);
    }

    @Test
    @DisplayName(value = "Filtra por permisos sin repetir roles que coinciden varias veces")
    void givenPermissionIds_whenFindAll_thenReturnsDistinctRoles() {
        // Given
        List<Permission> permissions = permissionRepository.saveAll(
                PermissionTestData.generateForModule(
                        PermissionTestConstants.MODULE));
        Role expectedRole = RoleTestData.aRole()
                .build();
        expectedRole.setPermissions(permissions);
        repository.save(expectedRole);
        repository.save(RoleTestData.aRole().name(DIFFERENT_NAME).build());
        // When
        List<Role> roles = repository.findAll(RoleSpecification.hasPermissions(
                permissions.stream().map(Permission::getId).toList()));
        // Then
        assertThat(roles).containsExactly(expectedRole);
    }

    @Test
    @DisplayName(value = "Devuelve todos los roles cuando el filtro de permisos está vacío")
    void givenEmptyPermissions_whenFindAll_thenReturnsAllRoles() {
        // Given
        Role role = repository.save(RoleTestData.aRole().build());
        // When
        List<Role> roles = repository.findAll(RoleSpecification.hasPermissions(Set.of()));
        // Then
        assertThat(roles).containsExactly(role);
    }

}
