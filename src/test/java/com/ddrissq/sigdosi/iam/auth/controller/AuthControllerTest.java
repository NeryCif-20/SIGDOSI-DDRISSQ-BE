package com.ddrissq.sigdosi.iam.auth.controller;

import com.ddrissq.sigdosi.common.error.HttpErrorDescriptor;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import com.ddrissq.sigdosi.iam.auth.cookie.model.AuthCookieNames;
import com.ddrissq.sigdosi.iam.auth.cookie.service.AuthCookieService;
import com.ddrissq.sigdosi.iam.auth.dto.AuthIdentifyRequest;
import com.ddrissq.sigdosi.iam.auth.dto.AuthLoginRequest;
import com.ddrissq.sigdosi.iam.auth.dto.AuthPasswordSetupRequest;
import com.ddrissq.sigdosi.iam.auth.dto.AuthPasswordValidateRequest;
import com.ddrissq.sigdosi.iam.auth.model.AuthResult;
import com.ddrissq.sigdosi.iam.auth.model.PasswordRequired;
import com.ddrissq.sigdosi.iam.auth.model.PasswordSetupRequired;
import com.ddrissq.sigdosi.iam.auth.service.AuthService;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import jakarta.servlet.http.Cookie;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.*;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.EMAIL;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@RequiredArgsConstructor
@WebMvcTest(controllers = AuthController.class)
class AuthControllerTest {

    private static final String BASE_URL = "/v1/auth";

    private final MockMvcTester mockMvcTester;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private AuthService service;

    @MockitoBean
    private AuthCookieService cookieService;

    @MockitoBean
    private ApplicationProperties applicationProperties;

    @Test
    @DisplayName(value = "Identificar a un usuario activo entrega la cookie del token de inicio de sesión")
    void givenActiveUser_whenIdentify_thenReturnsFlowTokenCookie() {
        // Given
        AuthIdentifyRequest request = new AuthIdentifyRequest(EMAIL);
        Instant expiresAt = Instant.now();
        given(service.identify(request))
                .willReturn(PasswordRequired.builder().flowToken(TOKEN).expiresAt(expiresAt).build());
        given(cookieService.createFlowTokenCookie(TOKEN, expiresAt))
                .willReturn(cookie(AuthCookieNames.FLOW_TOKEN, TOKEN));
        // When
        MvcTestResult result = post("/identify", request);
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON);
        assertThat(result).bodyJson().extractingPath("$.nextStep").isEqualTo("PASSWORD");
        assertThat(setCookies(result)).contains(AuthCookieNames.FLOW_TOKEN + "=" + TOKEN);
        verify(service).identify(request);
    }

    @Test
    @DisplayName(value = "Identificar a un usuario pendiente no entrega cookies")
    void givenPendingUser_whenIdentify_thenReturnsNoCookie() {
        // Given
        AuthIdentifyRequest request = new AuthIdentifyRequest(EMAIL);
        given(service.identify(request)).willReturn(PasswordSetupRequired.builder().build());
        // When
        MvcTestResult result = post("/identify", request);
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON);
        assertThat(result).bodyJson().extractingPath("$.nextStep").isEqualTo("CHECK_MAIL");
        assertThat(setCookies(result)).isEmpty();
        verify(service).identify(request);
        verifyNoInteractions(cookieService);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el correo no es válido")
    void givenInvalidEmail_whenIdentify_thenReturns400BadRequest() {
        // Given
        givenValidationMessage();
        // When
        MvcTestResult result = post("/identify", new AuthIdentifyRequest("sample"));
        // Then
        assertValidationProblem(result);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Iniciar sesión entrega el access token y la cookie de renovación")
    void givenValidCredentials_whenLogin_thenReturnsTokens() {
        // Given
        AuthLoginRequest request = new AuthLoginRequest(PASSWORD);
        AuthResult authResult = authResult();
        given(service.login(TOKEN, request)).willReturn(authResult);
        given(cookieService.deleteFlowTokenCookie()).willReturn(cookie(AuthCookieNames.FLOW_TOKEN, ""));
        givenRefreshCookie(authResult);
        // When
        MvcTestResult result = mockMvcTester.post()
                .uri(BASE_URL + "/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .cookie(new Cookie(AuthCookieNames.FLOW_TOKEN, TOKEN))
                .with(jwt())
                .exchange();
        // Then
        assertAccessToken(result);
        assertThat(setCookies(result)).contains(
                AuthCookieNames.FLOW_TOKEN + "=",
                AuthCookieNames.REFRESH_TOKEN + "=" + REFRESH_TOKEN);
        verify(service).login(TOKEN, request);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando falta la cookie del inicio de sesión")
    void givenMissingCookie_whenLogin_thenReturns400BadRequest() {
        // When
        MvcTestResult result = post("/login", new AuthLoginRequest(PASSWORD));
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Renovar la sesión entrega nuevas credenciales")
    void givenRefreshCookie_whenRefresh_thenReturnsNewTokens() {
        // Given
        AuthResult authResult = authResult();
        given(service.refresh(TOKEN)).willReturn(authResult);
        givenRefreshCookie(authResult);
        // When
        MvcTestResult result = postWithRefreshCookie("/refresh");
        // Then
        assertAccessToken(result);
        assertThat(setCookies(result)).contains(AuthCookieNames.REFRESH_TOKEN + "=" + REFRESH_TOKEN);
        verify(service).refresh(TOKEN);
    }

    @Test
    @DisplayName(value = "Devuelve 401 UNAUTHORIZED cuando el token de renovación no es válido")
    void givenInvalidRefreshToken_whenRefresh_thenReturns401Unauthorized() {
        // Given
        AuthenticationException exception = new AuthenticationException(
                IamErrorDescriptor.CREDENTIALS_INVALID);
        given(service.refresh(TOKEN)).willThrow(exception);
        given(messageService.getMessage(exception.getMessage())).willReturn(exception.getMessage());
        // When
        MvcTestResult result = postWithRefreshCookie("/refresh");
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.detail")
                .isEqualTo(IamErrorDescriptor.CREDENTIALS_INVALID.messageKey());
        assertThat(result).bodyJson().extractingPath("$.code")
                .isEqualTo(IamErrorDescriptor.CREDENTIALS_INVALID.code());
        verify(service).refresh(TOKEN);
    }

    @Test
    @DisplayName(value = "Solicitar la recuperación elimina la cookie del inicio de sesión")
    void givenFlowCookie_whenForgotPassword_thenReturns204() {
        // Given
        given(cookieService.deleteFlowTokenCookie()).willReturn(cookie(AuthCookieNames.FLOW_TOKEN, ""));
        // When
        MvcTestResult result = mockMvcTester.post()
                .uri(BASE_URL + "/password/forgot")
                .cookie(new Cookie(AuthCookieNames.FLOW_TOKEN, TOKEN))
                .with(jwt())
                .exchange();
        // Then
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        verify(service).sendForgotPasswordMail(TOKEN);
    }

    @Test
    @DisplayName(value = "Devuelve 204 NO CONTENT cuando el token de contraseña es válido")
    void givenValidToken_whenValidate_thenReturns204() {
        // Given
        AuthPasswordValidateRequest request = new AuthPasswordValidateRequest(TOKEN);
        // When
        MvcTestResult result = post("/password/token/validate", request);
        // Then
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        verify(service).validatePasswordToken(request);
    }

    @Test
    @DisplayName(value = "Configurar la contraseña entrega las credenciales de la sesión")
    void givenValidRequest_whenSetupPassword_thenReturnsTokens() {
        // Given
        AuthPasswordSetupRequest request = new AuthPasswordSetupRequest(TOKEN, PASSWORD, PASSWORD);
        AuthResult authResult = authResult();
        given(service.setupPassword(request)).willReturn(authResult);
        givenRefreshCookie(authResult);
        // When
        MvcTestResult result = post("/password/setup", request);
        // Then
        assertAccessToken(result);
        verify(service).setupPassword(request);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando las contraseñas no coinciden")
    void givenMismatchedPasswords_whenSetupPassword_thenReturns400BadRequest() {
        // Given
        givenValidationMessage();
        // When
        MvcTestResult result = post("/password/setup", new AuthPasswordSetupRequest(TOKEN, "one", "two"));
        // Then
        assertValidationProblem(result);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Cerrar sesión revoca el token de la cookie y la elimina")
    void givenRefreshCookie_whenLogout_thenRevokesAndDeletesCookie() {
        // Given
        given(cookieService.deleteRefreshTokenCookie()).willReturn(cookie(AuthCookieNames.REFRESH_TOKEN, ""));
        // When
        MvcTestResult result = postWithRefreshCookie("/logout");
        // Then
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        verify(service).logout(TOKEN);
    }

    @Test
    @DisplayName(value = "Cerrar sesión sin cookie responde igualmente con éxito")
    void givenNoCookie_whenLogout_thenReturns204WithoutCallingService() {
        // Given
        given(cookieService.deleteRefreshTokenCookie()).willReturn(cookie(AuthCookieNames.REFRESH_TOKEN, ""));
        // When
        MvcTestResult result = mockMvcTester.post()
                .uri(BASE_URL + "/logout")
                .with(jwt())
                .exchange();
        // Then
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        verifyNoInteractions(service);
    }

    private MvcTestResult post(String path, Object request) {
        return mockMvcTester.post()
                .uri(BASE_URL + path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(jwt())
                .exchange();
    }

    private MvcTestResult postWithRefreshCookie(String path) {
        return mockMvcTester.post()
                .uri(BASE_URL + path)
                .cookie(new Cookie(AuthCookieNames.REFRESH_TOKEN, TOKEN))
                .with(jwt())
                .exchange();
    }

    private ResponseCookie cookie(String name, String value) {
        return ResponseCookie.from(name, value)
                .build();
    }

    private AuthResult authResult() {
        return AuthResult.builder()
                .accessToken(ACCESS_TOKEN)
                .refreshToken(REFRESH_TOKEN)
                .expiresAt(Instant.now())
                .build();
    }

    private void givenRefreshCookie(AuthResult result) {
        given(cookieService.createRefreshTokenCookie(result.refreshToken(), result.expiresAt()))
                .willReturn(cookie(AuthCookieNames.REFRESH_TOKEN, result.refreshToken()));
    }

    private void givenValidationMessage() {
        String key = HttpErrorDescriptor.REQUEST_VALIDATION_FAILED.messageKey();
        given(messageService.getMessage(key)).willReturn(key);
    }

    private List<String> setCookies(MvcTestResult result) {
        return result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
    }

    private void assertValidationProblem(MvcTestResult result) {
        assertThat(result)
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo(HttpErrorDescriptor.REQUEST_VALIDATION_FAILED.messageKey());
    }

    private void assertAccessToken(MvcTestResult result) {
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .extractingPath("$.accessToken")
                .isEqualTo(ACCESS_TOKEN);
    }

}
