package com.ddrissq.sigdosi.iam.role.repository;

import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.iam.user.support.UserProfileTestData;
import com.ddrissq.sigdosi.iam.user.support.UserTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class RoleRepositoryTest {

    private final RoleRepository repository;
    private final UserRepository userRepository;

    private Role existingRole;

    @BeforeEach
    void setUp() {
        existingRole = repository.save(RoleTestData.aRole().build());
    }

    @Test
    @DisplayName(value = "Reconoce un nombre existente ignorando mayúsculas")
    void givenExistingName_whenExistsByName_thenReturnsTrueIgnoringCase() {
        // When + Then
        assertThat(repository.existsByNameIgnoreCase(NAME.toUpperCase())).isTrue();
        assertThat(repository.existsByNameIgnoreCase(DIFFERENT_NAME)).isFalse();
    }

    @Test
    @DisplayName(value = "Excluye el propio rol al comprobar nombres duplicados")
    void givenOwnId_whenExistsByNameAndIdNot_thenExcludesIt() {
        // When + Then
        assertThat(repository.existsByNameIgnoreCaseAndIdNot(NAME, existingRole.getId())).isFalse();
        assertThat(repository.existsByNameIgnoreCaseAndIdNot(NAME, DIFFERENT_ID)).isTrue();
    }

    @Test
    @DisplayName(value = "Indica si un rol tiene usuarios asignados")
    void givenRole_whenExistsUsersByRoleId_thenReflectsAssignments() {
        // Given
        boolean before = repository.existsUsersByRoleId(existingRole.getId());
        User user = UserTestData.aUser()
                .role(existingRole)
                .build();
        user.setProfile(UserProfileTestData.aProfile().build());
        userRepository.save(user);
        // When
        boolean after = repository.existsUsersByRoleId(existingRole.getId());
        // Then
        assertThat(before).isFalse();
        assertThat(after).isTrue();
    }

}
