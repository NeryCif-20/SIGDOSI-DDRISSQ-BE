package com.ddrissq.sigdosi.iam.user.service;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.service.PasswordTokenService;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.service.RefreshTokenService;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import com.ddrissq.sigdosi.iam.exception.AuthorizationException;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.model.PermissionAction;
import com.ddrissq.sigdosi.iam.permission.support.PermissionTestData;
import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.service.RoleService;
import com.ddrissq.sigdosi.iam.role.support.RoleTestConstants;
import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import com.ddrissq.sigdosi.iam.security.authorization.PrivilegePolicy;
import com.ddrissq.sigdosi.iam.security.provider.CurrentUserProvider;
import com.ddrissq.sigdosi.iam.user.dto.*;
import com.ddrissq.sigdosi.iam.user.error.UserErrorDescriptor;
import com.ddrissq.sigdosi.iam.user.mapper.UserMapper;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.iam.user.support.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository repository;

    @Mock
    private UserMapper mapper;

    @Mock
    private RoleService roleService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private StorageService storage;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private PrivilegePolicy privilegePolicy;

    @Mock
    private PasswordTokenService passwordTokenService;

    @InjectMocks
    private UserServiceImpl service;

    @Test
    @DisplayName(value = "Lanza ResourceNotFoundException cuando el usuario no existe")
    void givenNonExistingId_whenGet_thenThrowsResourceNotFoundException() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.get(ID), ResourceNotFoundException.class, UserErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Lanza ResourceNotFoundException cuando no existe un usuario con el correo")
    void givenUnknownEmail_whenGetByEmail_thenThrowsResourceNotFoundException() {
        // Given
        given(repository.findSharedByEmail(EMAIL)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.getByEmailOrThrow(EMAIL),
                ResourceNotFoundException.class, UserErrorDescriptor.NOT_FOUND);
        verify(repository).findSharedByEmail(EMAIL);
    }

    @Test
    @DisplayName(value = "Crea un usuario pendiente con una contraseña aleatoria cifrada")
    void givenValidRequest_whenCreate_thenSavesPendingUser() {
        // Given
        UserCreateRequest request = UserCreateRequestTestData.aRequest()
                .build();
        Role role = role();
        User user = UserTestData.aUser()
                .status(null)
                .build();
        UserResponse expectedResponse = UserResponseTestData.aResponse()
                .build();
        given(privilegePolicy.lockAndLoadActor("USERS_CREATE")).willReturn(actor("USERS_CREATE"));
        given(roleService.getByIdOrThrow(request.role())).willReturn(role);
        given(passwordEncoder.encode(any())).willReturn(PASSWORD_HASH);
        given(mapper.toUser(request)).willReturn(user);
        given(mapper.toProfile(request)).willReturn(UserProfileTestData.aProfile().build());
        given(repository.save(user)).willReturn(user);
        given(mapper.toResponse(user)).willReturn(expectedResponse);
        // When
        UserResponse response = service.create(request);
        // Then
        assertThat(response).isEqualTo(expectedResponse);
        assertThat(user.getStatus()).isEqualTo(UserStatus.PENDING);
        assertThat(user.getRole()).isEqualTo(role);
        assertThat(user.getPasswordHash()).isEqualTo(PASSWORD_HASH);
        verify(privilegePolicy).lockAndLoadActor("USERS_CREATE");
        verify(roleService).getByIdOrThrow(request.role());
        verify(passwordEncoder).encode(any());
        verify(mapper).toUser(request);
        verify(mapper).toProfile(request);
        verify(repository).save(user);
        verify(mapper).toResponse(user);
    }

    @Test
    @DisplayName(value = "Rechaza la creación cuando el correo ya existe")
    void givenDuplicateEmail_whenCreate_thenThrowsResourceAlreadyExistsException() {
        // Given
        given(repository.existsByEmailIgnoreCase(EMAIL)).willReturn(true);
        // When + Then
        assertError(() -> service.create(UserCreateRequestTestData.aRequest().build()),
                ResourceAlreadyExistsException.class, UserErrorDescriptor.EMAIL_ALREADY_EXISTS);
        verify(repository).existsByEmailIgnoreCase(EMAIL);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName(value = "Rechaza la creación cuando el CUI ya existe")
    void givenDuplicateCui_whenCreate_thenThrowsResourceAlreadyExistsException() {
        // Given
        given(repository.existsByProfileCui(CUI)).willReturn(true);
        // When + Then
        assertError(() -> service.create(UserCreateRequestTestData.aRequest().build()),
                ResourceAlreadyExistsException.class, UserErrorDescriptor.CUI_ALREADY_EXISTS);
        verify(repository).existsByProfileCui(CUI);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName(value = "Rechaza la creación cuando el teléfono ya existe")
    void givenDuplicatePhoneNumber_whenCreate_thenThrowsResourceAlreadyExistsException() {
        // Given
        given(repository.existsByProfilePhoneNumber(PHONE_NUMBER)).willReturn(true);
        // When + Then
        assertError(() -> service.create(UserCreateRequestTestData.aRequest().build()),
                ResourceAlreadyExistsException.class, UserErrorDescriptor.PHONE_NUMBER_ALREADY_EXISTS);
        verify(repository).existsByProfilePhoneNumber(PHONE_NUMBER);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName(value = "Impide asignar al crear un rol con permisos que el actor no posee")
    void givenExceedingRole_whenCreate_thenThrowsAuthorizationException() {
        // Given
        UserCreateRequest request = UserCreateRequestTestData.aRequest()
                .build();
        given(privilegePolicy.lockAndLoadActor("USERS_CREATE")).willReturn(actor("USERS_CREATE"));
        given(roleService.getByIdOrThrow(request.role()))
                .willReturn(role(permission("DMS", PermissionAction.READ)));
        // When + Then
        assertError(() -> service.create(request),
                AuthorizationException.class, IamErrorDescriptor.PRIVILEGE_EXCEEDED);
        verify(roleService).getByIdOrThrow(request.role());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName(value = "Deshabilitar a un usuario revoca sus sesiones")
    void givenActiveUser_whenDisable_thenRevokesSessions() {
        // Given
        User user = givenTarget(UserStatus.ACTIVE, role(), "USER_STATUS_UPDATE");
        // When
        service.update(ID, UserUpdateRequestTestData.aRequest().status(UserStatus.DISABLED).build());
        // Then
        assertThat(user.getStatus()).isEqualTo(UserStatus.DISABLED);
        verify(refreshTokenService).revokeAllByUser(ID);
    }

    @Test
    @DisplayName(value = "Habilitar a un usuario revoca las sesiones que hubieran quedado")
    void givenDisabledUser_whenEnable_thenRevokesSessions() {
        // Given
        User user = givenTarget(UserStatus.DISABLED, role(), "USER_STATUS_UPDATE");
        // When
        service.update(ID, UserUpdateRequestTestData.aRequest().status(UserStatus.ACTIVE).build());
        // Then
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        verify(refreshTokenService).revokeAllByUser(ID);
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = {"ACTIVE", "DISABLED"})
    @DisplayName(value = "No permite cambiar el estado de un usuario pendiente")
    void givenPendingUser_whenChangeStatus_thenThrowsBusinessRuleException(UserStatus status) {
        // Given
        givenTarget(UserStatus.PENDING, role(), "USER_STATUS_UPDATE");
        // When + Then
        assertError(() -> service.update(ID, UserUpdateRequestTestData.aRequest().status(status).build()),
                BusinessRuleException.class, UserErrorDescriptor.STATUS_NOT_ALLOWED);
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    @DisplayName(value = "Edita los datos de un usuario pendiente que se envía con su mismo estado")
    void givenPendingUser_whenUpdateWithSameStatus_thenUpdatesData() {
        // Given
        User user = givenTarget(UserStatus.PENDING, role(), "USERS_UPDATE");
        UserUpdateRequest request = UserUpdateRequestTestData.aRequest()
                .status(UserStatus.PENDING)
                .firstName(FIRST_NAME)
                .build();
        // When
        service.update(ID, request);
        // Then
        assertThat(user.getStatus()).isEqualTo(UserStatus.PENDING);
        verify(mapper).update(request, user);
        verifyNoInteractions(refreshTokenService, passwordTokenService);
    }

    @Test
    @DisplayName(value = "Rechaza el estado pendiente de un usuario ya activado")
    void givenActivatedUser_whenUpdateWithPendingStatus_thenThrowsBusinessRuleException() {
        // Given
        givenTarget(UserStatus.ACTIVE, role(), "USERS_UPDATE", "USER_STATUS_UPDATE");
        // When + Then
        assertError(() -> service.update(ID, UserUpdateRequestTestData.aRequest()
                        .status(UserStatus.PENDING)
                        .email(DIFFERENT_EMAIL)
                        .build()),
                BusinessRuleException.class, UserErrorDescriptor.STATUS_NOT_ALLOWED);
        verifyNoInteractions(mapper, passwordTokenService);
    }

    @Test
    @DisplayName(value = "Rechaza el estado pendiente de un usuario ya activado sin permiso de estado")
    void givenOnlyUpdatePermission_whenUpdateActivatedUserWithPendingStatus_thenThrowsAccessDenied() {
        // Given
        givenTarget(UserStatus.ACTIVE, role(), "USERS_UPDATE");
        // When + Then
        assertThatThrownBy(() -> service.update(ID, UserUpdateRequestTestData.aRequest()
                .status(UserStatus.PENDING)
                .email(DIFFERENT_EMAIL)
                .build()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(mapper, passwordTokenService);
    }

    @Test
    @DisplayName(value = "Cambiar el correo revoca los tokens de contraseña")
    void givenNewEmail_whenUpdate_thenRevokesPasswordTokens() {
        // Given
        givenTarget(UserStatus.PENDING, role(), "USERS_UPDATE");
        // When
        service.update(ID, UserUpdateRequestTestData.aRequest().email(DIFFERENT_EMAIL).build());
        // Then
        verify(passwordTokenService).revokeAllByUser(ID);
    }

    @Test
    @DisplayName(value = "Un correo que solo difiere en mayúsculas no revoca los tokens de contraseña")
    void givenSameEmailInUpperCase_whenUpdate_thenKeepsPasswordTokens() {
        // Given
        givenTarget(UserStatus.PENDING, role(), "USERS_UPDATE");
        // When
        service.update(ID, UserUpdateRequestTestData.aRequest().email(EMAIL.toUpperCase()).build());
        // Then
        verify(repository).existsByEmailIgnoreCaseAndIdNot(EMAIL, ID);
        verifyNoInteractions(passwordTokenService);
    }

    @Test
    @DisplayName(value = "Cambiar el correo del perfil propio revoca los tokens de contraseña")
    void givenNewEmail_whenUpdateProfile_thenRevokesPasswordTokens() {
        // Given
        User user = target(UserStatus.ACTIVE, role());
        given(currentUserProvider.getUserId()).willReturn(ID);
        given(repository.findLockedById(ID)).willReturn(Optional.of(user));
        // When
        service.update(UserProfileUpdateRequestTestData.aRequest().email(DIFFERENT_EMAIL).build());
        // Then
        verify(currentUserProvider).getUserId();
        verify(repository).findLockedById(ID);
        verify(passwordTokenService).revokeAllByUser(ID);
    }

    @Test
    @DisplayName(value = "Impide que el actor cambie su propio estado")
    void givenSelf_whenChangeStatus_thenThrowsSelfModification() {
        // Given
        given(privilegePolicy.lockAndLoadActor("USERS_UPDATE", "USER_STATUS_UPDATE"))
                .willReturn(new PrivilegePolicy.Actor(ID, DIFFERENT_ID, Set.of("USER_STATUS_UPDATE")));
        given(repository.findLockedById(ID)).willReturn(Optional.of(target(UserStatus.ACTIVE, role())));
        // When + Then
        assertError(() -> service.update(ID,
                        UserUpdateRequestTestData.aRequest().status(UserStatus.DISABLED).build()),
                AuthorizationException.class, IamErrorDescriptor.SELF_MODIFICATION_FORBIDDEN);
        verify(repository).findLockedById(ID);
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    @DisplayName(value = "Impide cambiar los datos de un usuario con permisos equivalentes")
    void givenPeer_whenUpdateData_thenThrowsPeerModification() {
        // Given
        givenTarget(UserStatus.ACTIVE, role(permission("USERS", PermissionAction.UPDATE)), "USERS_UPDATE");
        // When + Then
        assertError(() -> service.update(ID,
                        UserUpdateRequestTestData.aRequest().email(DIFFERENT_EMAIL).build()),
                AuthorizationException.class, IamErrorDescriptor.PEER_MODIFICATION_FORBIDDEN);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Permite cambiar únicamente el estado de un usuario con permisos equivalentes")
    void givenPeer_whenChangeStatus_thenUpdatesStatus() {
        // Given
        User user = givenTarget(UserStatus.ACTIVE,
                role(permission("USER_STATUS", PermissionAction.UPDATE)), "USER_STATUS_UPDATE");
        // When
        service.update(ID, UserUpdateRequestTestData.aRequest().status(UserStatus.DISABLED).build());
        // Then
        assertThat(user.getStatus()).isEqualTo(UserStatus.DISABLED);
    }

    @Test
    @DisplayName(value = "Editar datos exige el permiso de edición de usuarios")
    void givenOnlyStatusPermission_whenUpdateData_thenThrowsAccessDenied() {
        // Given
        givenTarget(UserStatus.ACTIVE, role(), "USER_STATUS_UPDATE");
        // When + Then
        assertThatThrownBy(() -> service.update(ID,
                UserUpdateRequestTestData.aRequest().firstName(FIRST_NAME).build()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Cambiar el estado exige su permiso específico")
    void givenOnlyUpdatePermission_whenChangeStatus_thenThrowsAccessDenied() {
        // Given
        givenTarget(UserStatus.ACTIVE, role(), "USERS_UPDATE");
        // When + Then
        assertThatThrownBy(() -> service.update(ID,
                UserUpdateRequestTestData.aRequest().status(UserStatus.DISABLED).build()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    @DisplayName(value = "Impide administrar a un usuario con permisos que el actor no posee")
    void givenSuperiorUser_whenUpdate_thenThrowsPrivilegeExceeded() {
        // Given
        givenTarget(UserStatus.ACTIVE, role(permission("DMS", PermissionAction.READ)), "USERS_UPDATE");
        // When + Then
        assertError(() -> service.update(ID,
                        UserUpdateRequestTestData.aRequest().firstName(FIRST_NAME).build()),
                AuthorizationException.class, IamErrorDescriptor.PRIVILEGE_EXCEEDED);
    }

    @Test
    @DisplayName(value = "Rechaza actualizar con un correo que pertenece a otro usuario")
    void givenDuplicateEmail_whenUpdate_thenThrowsResourceAlreadyExistsException() {
        // Given
        givenTarget(UserStatus.ACTIVE, role(), "USERS_UPDATE");
        given(repository.existsByEmailIgnoreCaseAndIdNot(DIFFERENT_EMAIL, ID)).willReturn(true);
        // When + Then
        assertError(() -> service.update(ID,
                        UserUpdateRequestTestData.aRequest().email(DIFFERENT_EMAIL).build()),
                ResourceAlreadyExistsException.class, UserErrorDescriptor.EMAIL_ALREADY_EXISTS);
        verify(repository).existsByEmailIgnoreCaseAndIdNot(DIFFERENT_EMAIL, ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Devuelve una página de respuestas cuando existen usuarios que coinciden con los filtros")
    void givenValidPageableAndSearchRequest_whenGetAll_thenReturnsPageOfUserResponses() {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        User user = target(UserStatus.ACTIVE, role());
        UserResponse expectedResponse = UserResponseTestData.aResponse()
                .build();
        given(repository.findAll(ArgumentMatchers.<Specification<User>>any(), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(user), pageable, 1));
        given(mapper.toResponse(user)).willReturn(expectedResponse);
        // When
        Page<UserResponse> response = service.getAll(
                UserSearchRequestTestData.aUserSearchRequest().build(), pageable);
        // Then
        assertThat(response.getContent()).containsExactly(expectedResponse);
        verify(repository).findAll(ArgumentMatchers.<Specification<User>>any(), eq(pageable));
        verify(mapper).toResponse(user);
    }

    @Test
    @DisplayName(value = "Actualiza el perfil propio bloqueando al usuario actual")
    void givenCurrentUser_whenUpdateProfile_thenUpdatesOwnData() {
        // Given
        User user = target(UserStatus.ACTIVE, role());
        UserProfileUpdateRequest request = UserProfileUpdateRequestTestData.aRequest()
                .lastName(LAST_NAME)
                .build();
        given(currentUserProvider.getUserId()).willReturn(ID);
        given(repository.findLockedById(ID)).willReturn(Optional.of(user));
        // When
        service.update(request);
        // Then
        verify(currentUserProvider).getUserId();
        verify(repository).findLockedById(ID);
        verify(mapper).update(request, user);
        verifyNoInteractions(privilegePolicy);
    }

    @Test
    @DisplayName(value = "Reemplazar el avatar publica la eliminación del anterior")
    void givenExistingAvatar_whenUpdateAvatar_thenPublishesDeletionOfPreviousOne() {
        // Given
        User user = givenCurrentUser("old-avatar");
        given(storage.save(any(), any())).willReturn("new-avatar");
        // When
        service.updateAvatar(UserAvatarUpdateRequest.builder().build());
        // Then
        assertThat(user.getProfile().getAvatar()).isEqualTo("new-avatar");
        verify(storage).save(any(), any());
        verify(eventPublisher).publishEvent(StorageDeletedEvent.builder().path("old-avatar").build());
    }

    @Test
    @DisplayName(value = "Eliminar un avatar inexistente no publica ningún evento")
    void givenNoAvatar_whenDeleteAvatar_thenPublishesNothing() {
        // Given
        givenCurrentUser(null);
        // When
        service.deleteAvatar();
        // Then
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName(value = "Cambia la contraseña cuando la actual es correcta")
    void givenValidCurrentPassword_whenUpdatePassword_thenStoresNewHash() {
        // Given
        User user = target(UserStatus.ACTIVE, role());
        given(currentUserProvider.getUserId()).willReturn(ID);
        given(repository.findLockedById(ID)).willReturn(Optional.of(user));
        given(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).willReturn(true);
        given(passwordEncoder.encode("Other-password-1!")).willReturn("new-hash");
        // When
        service.updatePassword(new UserPasswordUpdateRequest(PASSWORD, "Other-password-1!", "Other-password-1!"));
        // Then
        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(currentUserProvider).getUserId();
        verify(repository).findLockedById(ID);
        verify(passwordEncoder).matches(PASSWORD, PASSWORD_HASH);
        verify(passwordEncoder).encode("Other-password-1!");
    }

    @Test
    @DisplayName(value = "Rechaza el cambio cuando la contraseña actual es incorrecta")
    void givenWrongCurrentPassword_whenUpdatePassword_thenThrowsAuthenticationException() {
        // Given
        User user = target(UserStatus.ACTIVE, role());
        given(currentUserProvider.getUserId()).willReturn(ID);
        given(repository.findLockedById(ID)).willReturn(Optional.of(user));
        // When + Then
        assertError(() -> service.updatePassword(new UserPasswordUpdateRequest(PASSWORD, "a", "a")),
                AuthenticationException.class, IamErrorDescriptor.CREDENTIALS_INVALID);
        assertThat(user.getPasswordHash()).isEqualTo(PASSWORD_HASH);
        verify(repository).findLockedById(ID);
        verify(passwordEncoder, never()).encode(any());
    }

    private User givenTarget(UserStatus status, Role role, String... authorities) {
        User user = target(status, role);
        given(privilegePolicy.lockAndLoadActor("USERS_UPDATE", "USER_STATUS_UPDATE"))
                .willReturn(actor(authorities));
        given(repository.findLockedById(ID)).willReturn(Optional.of(user));
        return user;
    }

    private User givenCurrentUser(String avatar) {
        User user = target(UserStatus.ACTIVE, role());
        user.getProfile().setAvatar(avatar);
        given(currentUserProvider.getUserId()).willReturn(ID);
        given(repository.findById(ID)).willReturn(Optional.of(user));
        return user;
    }

    private User target(UserStatus status, Role role) {
        User user = UserTestData.aUser()
                .role(role)
                .status(status)
                .build();
        user.setId(ID);
        user.setProfile(UserProfileTestData.aProfile().build());
        return user;
    }

    private Role role(Permission... permissions) {
        Role role = RoleTestData.aRole()
                .build();
        role.setId(RoleTestConstants.ID);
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
