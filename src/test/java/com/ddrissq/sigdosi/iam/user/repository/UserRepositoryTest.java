package com.ddrissq.sigdosi.iam.user.repository;

import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.repository.PermissionRepository;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestConstants;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestData;
import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.repository.RoleRepository;
import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import com.ddrissq.sigdosi.iam.security.authorization.UserAuthority;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.support.UserProfileTestData;
import com.ddrissq.sigdosi.iam.user.support.UserTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class UserRepositoryTest {

    private final UserRepository repository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    private Role role;
    private User user;

    @BeforeEach
    void setUp() {
        role = roleRepository.save(RoleTestData.aRole().build());
        User newUser = UserTestData.aUser()
                .role(role)
                .build();
        newUser.setProfile(UserProfileTestData.aProfile().build());
        user = repository.saveAndFlush(newUser);
    }

    @Test
    @DisplayName(value = "Comprueba correo, CUI y teléfono duplicados excluyendo al propio usuario")
    void givenExistingUser_whenExists_thenExcludesOwnId() {
        // When + Then
        assertThat(repository.existsByEmailIgnoreCase(EMAIL.toUpperCase())).isTrue();
        assertThat(repository.existsByProfileCui(CUI)).isTrue();
        assertThat(repository.existsByProfilePhoneNumber(PHONE_NUMBER)).isTrue();
        assertThat(repository.existsByEmailIgnoreCaseAndIdNot(EMAIL, user.getId())).isFalse();
        assertThat(repository.existsByProfileCuiAndIdNot(CUI, user.getId())).isFalse();
        assertThat(repository.existsByProfilePhoneNumberAndIdNot(PHONE_NUMBER, user.getId())).isFalse();
        assertThat(repository.existsByEmailIgnoreCaseAndIdNot(EMAIL, DIFFERENT_ID)).isTrue();
    }

    @Test
    @DisplayName(value = "Devuelve el estado sin autoridades cuando el rol no tiene permisos")
    void givenRoleWithoutPermissions_whenFindAuthorities_thenReturnsStatusOnly() {
        // When
        List<UserAuthority> authorities = repository.findAuthoritiesById(user.getId());
        // Then
        assertThat(authorities)
                .containsExactly(new UserAuthority(UserStatus.ACTIVE, null, null));
    }

    @Test
    @DisplayName(value = "Devuelve una autoridad por cada permiso del rol")
    void givenRoleWithPermissions_whenFindAuthorities_thenReturnsThem() {
        // Given
        List<Permission> permissions = permissionRepository.saveAll(
                PermissionTestData.generateForModule(
                        PermissionTestConstants.MODULE));
        role.setPermissions(permissions);
        roleRepository.saveAndFlush(role);
        // When
        List<UserAuthority> authorities = repository.findAuthoritiesById(user.getId());
        // Then
        assertThat(authorities)
                .extracting(UserAuthority::action)
                .containsExactlyInAnyOrderElementsOf(permissions.stream().map(Permission::getAction).toList());
    }

}
