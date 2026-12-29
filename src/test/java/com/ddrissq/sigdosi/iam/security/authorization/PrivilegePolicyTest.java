package com.ddrissq.sigdosi.iam.security.authorization;

import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthorizationException;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.model.PermissionAction;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestData;
import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import com.ddrissq.sigdosi.iam.security.provider.CurrentUserProvider;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.iam.user.support.UserTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.DIFFERENT_ID;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;

@ExtendWith(value = MockitoExtension.class)
class PrivilegePolicyTest {

    @Mock
    private UserRepository repository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private PrivilegePolicy policy;

    @Test
    @DisplayName(value = "Carga al actor después de adquirir el bloqueo de administración")
    void givenActiveActor_whenLockAndLoad_thenLocksBeforeLoading() {
        // Given
        givenActor(UserStatus.ACTIVE);
        given(repository.findAuthoritiesById(ID))
                .willReturn(List.of(new UserAuthority(UserStatus.ACTIVE, "USERS", PermissionAction.READ)));
        // When
        PrivilegePolicy.Actor actor = policy.lockAndLoadActor("USERS_READ");
        // Then
        InOrder order = inOrder(repository);
        order.verify(repository).lockAdministration();
        order.verify(repository).findById(ID);
        verify(repository).findAuthoritiesById(ID);
        assertThat(actor.userId()).isEqualTo(ID);
        assertThat(actor.authorities()).containsExactly("USERS_READ");
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = {"PENDING", "DISABLED"})
    @DisplayName(value = "Rechaza a un actor que no está activo")
    void givenInactiveActor_whenLockAndLoad_thenThrowsAccessDenied(UserStatus status) {
        // Given
        givenActor(status);
        // When + Then
        assertThatThrownBy(() -> policy.lockAndLoadActor("USERS_READ"))
                .isInstanceOf(AccessDeniedException.class);
        verify(repository).findById(ID);
    }

    @Test
    @DisplayName(value = "Rechaza a un actor sin ninguno de los permisos requeridos")
    void givenActorWithoutAuthority_whenLockAndLoad_thenThrowsAccessDenied() {
        // Given
        givenActor(UserStatus.ACTIVE);
        given(repository.findAuthoritiesById(ID))
                .willReturn(List.of(new UserAuthority(UserStatus.ACTIVE, null, null)));
        // When + Then
        assertThatThrownBy(() -> policy.lockAndLoadActor("USERS_UPDATE", "USER_STATUS_UPDATE"))
                .isInstanceOf(AccessDeniedException.class);
        verify(repository).findAuthoritiesById(ID);
    }

    @Test
    @DisplayName(value = "La equivalencia compara conjuntos de permisos del catálogo, no cantidades ni nombres")
    void givenRoles_whenIsEquivalentTo_thenComparesCatalogSets() {
        // Given
        PrivilegePolicy.Actor actor = actor("DMS_READ");
        // When + Then
        assertThat(actor.isEquivalentTo(role(
                permission("DMS", PermissionAction.READ),
                PermissionTestData.aPermission().build()))).isTrue();
        assertThat(actor.isEquivalentTo(role(permission("RISS", PermissionAction.READ)))).isFalse();
        assertThat(actor.isEquivalentTo(role())).isFalse();
    }

    @Test
    @DisplayName(value = "Solo cubre roles cuyos permisos del catálogo posee el actor")
    void givenRoles_whenRequireCovers_thenRejectsUnownedCatalogPermissions() {
        // Given
        PrivilegePolicy.Actor actor = actor("DMS_READ");
        // When + Then
        actor.requireCovers(role(
                permission("DMS", PermissionAction.READ),
                PermissionTestData.aPermission().build()));
        assertThatThrownBy(() -> actor.requireCovers(role(permission("RISS", PermissionAction.READ))))
                .isInstanceOf(AuthorizationException.class)
                .hasMessage(IamErrorDescriptor.PRIVILEGE_EXCEEDED.messageKey())
                .hasFieldOrPropertyWithValue("title", IamErrorDescriptor.PRIVILEGE_EXCEEDED.titleKey())
                .hasFieldOrPropertyWithValue("code", IamErrorDescriptor.PRIVILEGE_EXCEEDED.code());
        assertThatThrownBy(() -> actor.require("RISS_READ"))
                .isInstanceOf(AccessDeniedException.class);
    }

    private void givenActor(UserStatus status) {
        Role role = role();
        role.setId(DIFFERENT_ID);
        User user = UserTestData.aUser()
                .role(role)
                .status(status)
                .build();
        user.setId(ID);
        given(currentUserProvider.getUserId()).willReturn(ID);
        given(repository.findById(ID)).willReturn(Optional.of(user));
    }

    private PrivilegePolicy.Actor actor(String... authorities) {
        return new PrivilegePolicy.Actor(ID, DIFFERENT_ID, Set.of(authorities));
    }

    private Role role(Permission... permissions) {
        Role role = RoleTestData.aRole()
                .build();
        role.setPermissions(List.of(permissions));
        return role;
    }

    private Permission permission(String module, PermissionAction action) {
        return PermissionTestData.aPermission()
                .module(module)
                .action(action)
                .build();
    }

}
