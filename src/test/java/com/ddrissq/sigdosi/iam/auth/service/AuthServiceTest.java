package com.ddrissq.sigdosi.iam.auth.service;

import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import com.ddrissq.sigdosi.iam.auth.configuration.AuthProperties;
import com.ddrissq.sigdosi.iam.auth.dto.AuthIdentifyRequest;
import com.ddrissq.sigdosi.iam.auth.dto.AuthLoginRequest;
import com.ddrissq.sigdosi.iam.auth.dto.AuthPasswordSetupRequest;
import com.ddrissq.sigdosi.iam.auth.flowtoken.model.FlowToken;
import com.ddrissq.sigdosi.iam.auth.flowtoken.model.FlowTokenCreateResult;
import com.ddrissq.sigdosi.iam.auth.flowtoken.service.FlowTokenService;
import com.ddrissq.sigdosi.iam.auth.mail.service.AuthMailService;
import com.ddrissq.sigdosi.iam.auth.model.*;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordToken;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordTokenCreateResult;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.service.PasswordTokenService;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshToken;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshTokenIssueResult;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.service.RefreshTokenService;
import com.ddrissq.sigdosi.iam.auth.support.FlowTokenTestData;
import com.ddrissq.sigdosi.iam.auth.support.PasswordTokenTestData;
import com.ddrissq.sigdosi.iam.auth.support.RefreshTokenTestData;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import com.ddrissq.sigdosi.iam.security.jwt.service.JwtService;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.service.UserService;
import com.ddrissq.sigdosi.iam.user.support.UserProfileTestData;
import com.ddrissq.sigdosi.iam.user.support.UserTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.*;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserService userService;

    @Mock
    private AuthProperties props;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private FlowTokenService flowTokenService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private PasswordTokenService passwordTokenService;

    @Mock
    private AuthMailService mailService;

    @InjectMocks
    private AuthServiceImpl service;

    @Test
    @DisplayName(value = "Un usuario pendiente recibe el correo para configurar su contraseña")
    void givenPendingUser_whenIdentify_thenSendsSetupMail() {
        // Given
        User user = user(UserStatus.PENDING);
        given(userService.getByEmailOrThrow(EMAIL)).willReturn(user);
        given(passwordTokenService.create(user, PasswordSetupAction.SET))
                .willReturn(passwordTokenResult(user, PasswordSetupAction.SET));
        // When
        AuthIdentifyResult result = service.identify(identifyRequest());
        // Then
        assertThat(result.nextStep()).isEqualTo(AuthNextStep.CHECK_MAIL);
        verify(userService).getByEmailOrThrow(EMAIL);
        verify(passwordTokenService).create(user, PasswordSetupAction.SET);
        verify(mailService).sendPasswordSetupMail(any());
        verifyNoInteractions(flowTokenService);
    }

    @Test
    @DisplayName(value = "Un usuario activo recibe un token para continuar con su contraseña")
    void givenActiveUser_whenIdentify_thenReturnsFlowToken() {
        // Given
        User user = user(UserStatus.ACTIVE);
        given(userService.getByEmailOrThrow(EMAIL)).willReturn(user);
        given(flowTokenService.create(user))
                .willReturn(FlowTokenCreateResult.builder().token(TOKEN).expiresAt(Instant.now()).build());
        // When
        AuthIdentifyResult result = service.identify(identifyRequest());
        // Then
        assertThat(result)
                .isInstanceOfSatisfying(PasswordRequired.class,
                        required -> assertThat(required.flowToken()).isEqualTo(TOKEN));
        verify(userService).getByEmailOrThrow(EMAIL);
        verify(flowTokenService).create(user);
        verifyNoInteractions(mailService);
    }

    @Test
    @DisplayName(value = "El inicio de sesión consume el token y emite las credenciales")
    void givenValidPassword_whenLogin_thenConsumesFlowTokenAndIssuesCredentials() {
        // Given
        User user = user(UserStatus.ACTIVE);
        FlowToken flowToken = givenFlowToken(user);
        given(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).willReturn(true);
        givenCredentials(user);
        // When
        AuthResult result = service.login(TOKEN, new AuthLoginRequest(PASSWORD));
        // Then
        assertThat(result.accessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(result.refreshToken()).isEqualTo(REFRESH_TOKEN);
        assertThat(flowToken.getRevokedAt()).isNotNull();
        verify(passwordEncoder).matches(PASSWORD, PASSWORD_HASH);
    }

    @Test
    @DisplayName(value = "Una contraseña incorrecta no consume el token")
    void givenWrongPassword_whenLogin_thenThrowsWithoutConsumingToken() {
        // Given
        FlowToken flowToken = givenFlowToken(user(UserStatus.ACTIVE));
        // When + Then
        assertThatThrownBy(() -> service.login(TOKEN, new AuthLoginRequest(PASSWORD)))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage(IamErrorDescriptor.CREDENTIALS_INVALID.messageKey())
                .hasFieldOrPropertyWithValue("title", IamErrorDescriptor.CREDENTIALS_INVALID.titleKey())
                .hasFieldOrPropertyWithValue("code", IamErrorDescriptor.CREDENTIALS_INVALID.code());
        assertThat(flowToken.getRevokedAt()).isNull();
        verify(passwordEncoder).matches(PASSWORD, PASSWORD_HASH);
        verifyNoInteractions(refreshTokenService, jwtService);
    }

    @Test
    @DisplayName(value = "Un usuario deshabilitado no puede iniciar sesión")
    void givenDisabledUser_whenLogin_thenThrowsAuthenticationDisabled() {
        // Given
        givenFlowToken(user(UserStatus.DISABLED));
        given(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).willReturn(true);
        // When + Then
        assertDisabled(() -> service.login(TOKEN, new AuthLoginRequest(PASSWORD)));
        verify(passwordEncoder).matches(PASSWORD, PASSWORD_HASH);
        verifyNoInteractions(refreshTokenService, jwtService);
    }

    @Test
    @DisplayName(value = "Renovar rota el token y emite un nuevo access token")
    void givenValidRefreshToken_whenRefresh_thenRotatesIt() {
        // Given
        User user = user(UserStatus.ACTIVE);
        RefreshToken refreshToken = RefreshTokenTestData.aRefreshToken()
                .user(user)
                .build();
        given(refreshTokenService.getByTokenOrThrow(TOKEN)).willReturn(refreshToken);
        given(refreshTokenService.rotate(refreshToken)).willReturn(issueResult());
        givenAccessToken();
        // When
        AuthResult result = service.refresh(TOKEN);
        // Then
        assertThat(result.refreshToken()).isEqualTo(REFRESH_TOKEN);
        assertThat(result.accessToken()).isEqualTo(ACCESS_TOKEN);
        verify(refreshTokenService).getByTokenOrThrow(TOKEN);
        verify(refreshTokenService).rotate(refreshToken);
    }

    @Test
    @DisplayName(value = "Un usuario deshabilitado no puede renovar su sesión")
    void givenDisabledUser_whenRefresh_thenThrowsWithoutRotating() {
        // Given
        RefreshToken refreshToken = RefreshTokenTestData.aRefreshToken()
                .user(user(UserStatus.DISABLED))
                .build();
        given(refreshTokenService.getByTokenOrThrow(TOKEN)).willReturn(refreshToken);
        // When + Then
        assertDisabled(() -> service.refresh(TOKEN));
        verify(refreshTokenService).getByTokenOrThrow(TOKEN);
        verify(refreshTokenService, never()).rotate(any());
        verifyNoInteractions(jwtService);
    }

    @Test
    @DisplayName(value = "La recuperación envía el correo y consume el token")
    void givenActiveUser_whenForgotPassword_thenSendsMailAndConsumesToken() {
        // Given
        User user = user(UserStatus.ACTIVE);
        FlowToken flowToken = givenFlowToken(user);
        given(passwordTokenService.create(user, PasswordSetupAction.RESET))
                .willReturn(passwordTokenResult(user, PasswordSetupAction.RESET));
        // When
        service.sendForgotPasswordMail(TOKEN);
        // Then
        assertThat(flowToken.getRevokedAt()).isNotNull();
        verify(passwordTokenService).create(user, PasswordSetupAction.RESET);
        verify(mailService).sendPasswordSetupMail(any());
    }

    @Test
    @DisplayName(value = "La recuperación de un usuario deshabilitado no envía correo")
    void givenDisabledUser_whenForgotPassword_thenSendsNothing() {
        // Given
        FlowToken flowToken = givenFlowToken(user(UserStatus.DISABLED));
        // When
        service.sendForgotPasswordMail(TOKEN);
        // Then
        assertThat(flowToken.getRevokedAt()).isNotNull();
        verifyNoInteractions(mailService, passwordTokenService);
    }

    @Test
    @DisplayName(value = "Configurar la contraseña activa al usuario pendiente y consume el token")
    void givenPendingUser_whenSetupPassword_thenActivatesUser() {
        // Given
        User user = user(UserStatus.PENDING);
        PasswordToken passwordToken = givenPasswordToken(user);
        given(passwordEncoder.encode(PASSWORD)).willReturn("new-hash");
        givenCredentials(user);
        // When
        service.setupPassword(new AuthPasswordSetupRequest(TOKEN, PASSWORD, PASSWORD));
        // Then
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        assertThat(passwordToken.getRevokedAt()).isNotNull();
        verify(passwordEncoder).encode(PASSWORD);
    }

    @Test
    @DisplayName(value = "Un usuario deshabilitado no puede configurar su contraseña")
    void givenDisabledUser_whenSetupPassword_thenThrowsWithoutChanges() {
        // Given
        User user = user(UserStatus.DISABLED);
        givenPasswordToken(user);
        // When + Then
        assertDisabled(() -> service.setupPassword(new AuthPasswordSetupRequest(TOKEN, PASSWORD, PASSWORD)));
        assertThat(user.getPasswordHash()).isEqualTo(PASSWORD_HASH);
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    @DisplayName(value = "Cerrar sesión revoca la familia del token")
    void givenRefreshToken_whenLogout_thenRevokesFamily() {
        // When
        service.logout(TOKEN);
        // Then
        verify(refreshTokenService).revokeFamilyByToken(TOKEN);
    }

    private void assertDisabled(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AuthenticationException.class)
                .hasMessage(IamErrorDescriptor.AUTHENTICATION_DISABLED.messageKey())
                .hasFieldOrPropertyWithValue("title", IamErrorDescriptor.AUTHENTICATION_DISABLED.titleKey())
                .hasFieldOrPropertyWithValue("code", IamErrorDescriptor.AUTHENTICATION_DISABLED.code());
    }

    private AuthIdentifyRequest identifyRequest() {
        return AuthIdentifyRequest.builder()
                .email(EMAIL)
                .build();
    }

    private User user(UserStatus status) {
        User user = UserTestData.aUser()
                .status(status)
                .build();
        user.setId(ID);
        user.setProfile(UserProfileTestData.aProfile().build());
        return user;
    }

    private FlowToken givenFlowToken(User user) {
        FlowToken flowToken = FlowTokenTestData.aFlowToken()
                .user(user)
                .build();
        given(flowTokenService.getByTokenOrThrow(TOKEN)).willReturn(flowToken);
        return flowToken;
    }

    private PasswordToken givenPasswordToken(User user) {
        PasswordToken passwordToken = PasswordTokenTestData.aPasswordToken()
                .user(user)
                .build();
        given(passwordTokenService.getByTokenOrThrow(TOKEN)).willReturn(passwordToken);
        return passwordToken;
    }

    private void givenCredentials(User user) {
        given(refreshTokenService.create(user)).willReturn(issueResult());
        givenAccessToken();
    }

    private void givenAccessToken() {
        given(props.accessToken()).willReturn(new ApplicationProperties.TokenProperties(TIME_TO_LIVE));
        given(jwtService.generate(any())).willReturn(ACCESS_TOKEN);
    }

    private RefreshTokenIssueResult issueResult() {
        return RefreshTokenIssueResult.builder()
                .token(REFRESH_TOKEN)
                .expiresAt(Instant.now().plus(TIME_TO_LIVE))
                .build();
    }

    private PasswordTokenCreateResult passwordTokenResult(User user, PasswordSetupAction action) {
        return PasswordTokenCreateResult.builder()
                .user(user)
                .token(TOKEN)
                .purpose(action)
                .expiresAt(Instant.now())
                .build();
    }

}
