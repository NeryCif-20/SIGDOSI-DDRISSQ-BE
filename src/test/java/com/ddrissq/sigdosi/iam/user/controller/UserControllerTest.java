package com.ddrissq.sigdosi.iam.user.controller;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.error.HttpErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import com.ddrissq.sigdosi.iam.exception.AuthorizationException;
import com.ddrissq.sigdosi.iam.user.dto.*;
import com.ddrissq.sigdosi.iam.user.error.UserErrorDescriptor;
import com.ddrissq.sigdosi.iam.user.service.UserService;
import com.ddrissq.sigdosi.iam.user.support.*;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@RequiredArgsConstructor
@WebMvcTest(controllers = UserController.class)
class UserControllerTest {

    private static final String BASE_URL = "/v1/users";

    private final MockMvcTester mockMvcTester;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private UserService service;

    @MockitoBean
    private ApplicationProperties applicationProperties;

    @Test
    @DisplayName(value = "Devuelve 200 OK y la respuesta del usuario cuando el ID existe")
    void givenExistingId_whenGet_thenReturns200AndUserResponse() {
        // Given
        UserResponse response = UserResponseTestData.aResponse()
                .build();
        given(service.get(ID)).willReturn(response);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).get(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 404 NOT FOUND cuando el usuario buscado no existe")
    void givenNonExistingId_whenGet_thenReturns404NotFound() {
        // Given
        ResourceNotFoundException exception = new ResourceNotFoundException(
                UserErrorDescriptor.NOT_FOUND);
        given(service.get(ID)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.NOT_FOUND, UserErrorDescriptor.NOT_FOUND);
        verify(service).get(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 201 CREATED y el usuario creado cuando los datos son válidos")
    void givenValidRequest_whenCreate_thenReturns201Created() {
        // Given
        UserCreateRequest request = UserCreateRequestTestData.aRequest()
                .build();
        UserResponse response = UserResponseTestData.aResponse()
                .build();
        given(service.create(request)).willReturn(response);
        // When
        MvcTestResult result = send(HttpMethodName.POST, BASE_URL, request);
        // Then
        assertResponse(result, HttpStatus.CREATED, response);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el DTO de creación no es válido")
    void givenInvalidRequest_whenCreate_thenReturns400BadRequest() {
        // Given
        UserCreateRequest request = UserCreateRequestTestData.aRequest()
                .email("sample")
                .cui("123")
                .build();
        givenValidationMessage();
        // When
        MvcTestResult result = send(HttpMethodName.POST, BASE_URL, request);
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, HttpErrorDescriptor.REQUEST_VALIDATION_FAILED);
        assertThat(result).bodyJson().extractingPath("$.errors.email").isNotNull();
        assertThat(result).bodyJson().extractingPath("$.errors.cui").isNotNull();
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 409 CONFLICT cuando el correo ya está registrado")
    void givenDuplicateEmail_whenCreate_thenReturns409Conflict() {
        // Given
        UserCreateRequest request = UserCreateRequestTestData.aRequest()
                .build();
        ResourceAlreadyExistsException exception = new ResourceAlreadyExistsException(
                UserErrorDescriptor.EMAIL_ALREADY_EXISTS);
        given(service.create(request)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = send(HttpMethodName.POST, BASE_URL, request);
        // Then
        assertProblem(result, HttpStatus.CONFLICT, UserErrorDescriptor.EMAIL_ALREADY_EXISTS);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK cuando la actualización parcial es válida")
    void givenValidRequest_whenUpdate_thenReturns200Ok() {
        // Given
        UserUpdateRequest request = UserUpdateRequestTestData.aRequest()
                .phoneNumber("")
                .build();
        UserResponse response = UserResponseTestData.aResponse()
                .build();
        given(service.update(ID, request)).willReturn(response);
        // When
        MvcTestResult result = send(HttpMethodName.PATCH, BASE_URL + "/" + ID, request);
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).update(ID, request);
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "123456789", "abcdefgh", "        "})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el teléfono tiene un formato incorrecto")
    void givenInvalidPhoneNumber_whenUpdate_thenReturns400BadRequest(String phoneNumber) {
        // Given
        UserUpdateRequest request = UserUpdateRequestTestData.aRequest()
                .phoneNumber(phoneNumber)
                .build();
        givenValidationMessage();
        // When
        MvcTestResult result = send(HttpMethodName.PATCH, BASE_URL + "/" + ID, request);
        MvcTestResult ownResult = send(HttpMethodName.PATCH, BASE_URL + "/me",
                UserProfileUpdateRequestTestData.aRequest().phoneNumber(phoneNumber).build());
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, HttpErrorDescriptor.REQUEST_VALIDATION_FAILED);
        assertProblem(ownResult, HttpStatus.BAD_REQUEST, HttpErrorDescriptor.REQUEST_VALIDATION_FAILED);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 403 FORBIDDEN cuando el actor intenta cambiar su propio estado")
    void givenSelfModification_whenUpdate_thenReturns403Forbidden() {
        // Given
        UserUpdateRequest request = UserUpdateRequestTestData.aRequest()
                .build();
        AuthorizationException exception = new AuthorizationException(
                IamErrorDescriptor.SELF_MODIFICATION_FORBIDDEN);
        given(service.update(ID, request)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = send(HttpMethodName.PATCH, BASE_URL + "/" + ID, request);
        // Then
        assertProblem(result, HttpStatus.FORBIDDEN, IamErrorDescriptor.SELF_MODIFICATION_FORBIDDEN);
        verify(service).update(ID, request);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y la página de usuarios filtrada")
    void givenSearchParams_whenGetAll_thenReturns200AndPage() {
        // Given
        Page<UserResponse> page = new PageImpl<>(List.of(UserResponseTestData.aResponse().build()));
        given(service.getAll(any(UserSearchRequest.class), any(Pageable.class))).willReturn(page);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param("statuses", "ACTIVE")
                .with(jwt())
                .exchange();
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .extractingPath("$.content[0].id")
                .isEqualTo(ID.toString());
        verify(service).getAll(any(UserSearchRequest.class), any(Pageable.class));
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y el usuario actual")
    void givenAuthenticatedUser_whenGetMe_thenReturns200() {
        // Given
        UserResponse response = UserResponseTestData.aResponse()
                .build();
        given(service.get()).willReturn(response);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/me")
                .with(jwt())
                .exchange();
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).get();
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK cuando el usuario actualiza su perfil")
    void givenValidProfileRequest_whenUpdateMe_thenReturns200() {
        // Given
        UserProfileUpdateRequest request = UserProfileUpdateRequestTestData.aRequest()
                .firstName(FIRST_NAME)
                .build();
        UserResponse response = UserResponseTestData.aResponse()
                .build();
        given(service.update(request)).willReturn(response);
        // When
        MvcTestResult result = send(HttpMethodName.PATCH, BASE_URL + "/me", request);
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).update(request);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK cuando se sube un avatar de un tipo permitido")
    void givenPngAvatar_whenUpdateAvatar_thenReturns200() {
        // Given
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
        MockMultipartFile avatar = new MockMultipartFile("avatar", "avatar.png", "image/png", png);
        given(service.updateAvatar(any())).willReturn(UserResponseTestData.aResponse().build());
        // When
        MvcTestResult result = mockMvcTester.patch()
                .uri(BASE_URL + "/me/avatar")
                .multipart()
                .file(avatar)
                .with(jwt())
                .exchange();
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON);
        verify(service).updateAvatar(any());
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el avatar no es una imagen permitida")
    void givenTextAvatar_whenUpdateAvatar_thenReturns400BadRequest() {
        // Given
        MockMultipartFile avatar = new MockMultipartFile(
                "avatar", "avatar.png", "image/png", "texto".getBytes());
        givenValidationMessage();
        // When
        MvcTestResult result = mockMvcTester.patch()
                .uri(BASE_URL + "/me/avatar")
                .multipart()
                .file(avatar)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, HttpErrorDescriptor.REQUEST_VALIDATION_FAILED);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK cuando el usuario elimina su avatar")
    void givenAuthenticatedUser_whenDeleteAvatar_thenReturns200() {
        // Given
        given(service.deleteAvatar()).willReturn(UserResponseTestData.aResponse().build());
        // When
        MvcTestResult result = mockMvcTester.delete()
                .uri(BASE_URL + "/me/avatar")
                .with(jwt())
                .exchange();
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON);
        verify(service).deleteAvatar();
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando la confirmación de contraseña no coincide")
    void givenMismatchedConfirmation_whenUpdatePassword_thenReturns400BadRequest() {
        // Given
        givenValidationMessage();
        // When
        MvcTestResult result = send(HttpMethodName.PATCH, BASE_URL + "/me/password",
                new UserPasswordUpdateRequest(PASSWORD, "one", "two"));
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, HttpErrorDescriptor.REQUEST_VALIDATION_FAILED);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 401 UNAUTHORIZED cuando la contraseña actual es incorrecta")
    void givenWrongCurrentPassword_whenUpdatePassword_thenReturns401Unauthorized() {
        // Given
        UserPasswordUpdateRequest request = new UserPasswordUpdateRequest(PASSWORD, "new", "new");
        AuthenticationException exception = new AuthenticationException(
                IamErrorDescriptor.CREDENTIALS_INVALID);
        willThrow(exception).given(service).updatePassword(request);
        givenMessage(exception);
        // When
        MvcTestResult result = send(HttpMethodName.PATCH, BASE_URL + "/me/password", request);
        // Then
        assertProblem(result, HttpStatus.UNAUTHORIZED, IamErrorDescriptor.CREDENTIALS_INVALID);
        verify(service).updatePassword(request);
    }

    private enum HttpMethodName {
        POST, PATCH
    }

    private MvcTestResult send(HttpMethodName method, String url, Object request) {
        var builder = method == HttpMethodName.POST
                ? mockMvcTester.post()
                : mockMvcTester.patch();
        return builder.uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(jwt())
                .exchange();
    }

    private void givenMessage(BaseException exception) {
        given(messageService.getMessage(exception.getMessage()))
                .willReturn(exception.getMessage());
    }

    private void givenValidationMessage() {
        ErrorDescriptor descriptor = HttpErrorDescriptor.REQUEST_VALIDATION_FAILED;
        given(messageService.getMessage(descriptor.messageKey()))
                .willReturn(descriptor.messageKey());
    }

    private void assertResponse(MvcTestResult result, HttpStatus status, UserResponse response) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .convertTo(UserResponse.class)
                .isEqualTo(response);
    }

    private void assertProblem(MvcTestResult result, HttpStatus status, ErrorDescriptor descriptor) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo(descriptor.messageKey());
    }

}
