package com.ddrissq.sigdosi.iam.role.controller;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.error.HttpErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthorizationException;
import com.ddrissq.sigdosi.iam.role.dto.RoleCreateRequest;
import com.ddrissq.sigdosi.iam.role.dto.RoleResponse;
import com.ddrissq.sigdosi.iam.role.dto.RoleSearchRequest;
import com.ddrissq.sigdosi.iam.role.dto.RoleUpdateRequest;
import com.ddrissq.sigdosi.iam.role.error.RoleErrorDescriptor;
import com.ddrissq.sigdosi.iam.role.service.RoleService;
import com.ddrissq.sigdosi.iam.role.support.RoleCreateRequestTestData;
import com.ddrissq.sigdosi.iam.role.support.RoleResponseTestData;
import com.ddrissq.sigdosi.iam.role.support.RoleUpdateRequestTestData;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@RequiredArgsConstructor
@WebMvcTest(controllers = RoleController.class)
class RoleControllerTest {

    private static final String BASE_URL = "/v1/roles";

    private final MockMvcTester mockMvcTester;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private RoleService service;

    @Test
    @DisplayName(value = "Devuelve 200 OK y la respuesta del rol cuando el ID existe")
    void givenExistingId_whenGet_thenReturns200AndRoleResponse() {
        // Given
        RoleResponse response = RoleResponseTestData.aResponse()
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
    @DisplayName(value = "Devuelve 404 NOT FOUND cuando el rol buscado no existe")
    void givenNonExistingId_whenGet_thenReturns404NotFound() {
        // Given
        ResourceNotFoundException exception = new ResourceNotFoundException(
                RoleErrorDescriptor.NOT_FOUND);
        given(service.get(ID)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.NOT_FOUND, RoleErrorDescriptor.NOT_FOUND);
        verify(service).get(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 201 CREATED y el rol creado cuando los datos son válidos")
    void givenValidRequest_whenCreate_thenReturns201Created() {
        // Given
        RoleCreateRequest request = RoleCreateRequestTestData.aRequest()
                .build();
        RoleResponse response = RoleResponseTestData.aResponse()
                .build();
        given(service.create(request)).willReturn(response);
        // When
        MvcTestResult result = create(request);
        // Then
        assertResponse(result, HttpStatus.CREATED, response);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el nombre del rol está en blanco")
    void givenBlankName_whenCreate_thenReturns400BadRequest() {
        // Given
        ErrorDescriptor descriptor = HttpErrorDescriptor.REQUEST_VALIDATION_FAILED;
        RoleCreateRequest request = RoleCreateRequestTestData.aRequest()
                .name(" ")
                .build();
        given(messageService.getMessage(descriptor.messageKey()))
                .willReturn(descriptor.messageKey());
        // When
        MvcTestResult result = create(request);
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors.name")
                .isNotNull();
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 409 CONFLICT cuando ya existe un rol con el mismo nombre")
    void givenDuplicateName_whenCreate_thenReturns409Conflict() {
        // Given
        RoleCreateRequest request = RoleCreateRequestTestData.aRequest()
                .build();
        ResourceAlreadyExistsException exception = new ResourceAlreadyExistsException(
                RoleErrorDescriptor.ALREADY_EXISTS);
        given(service.create(request)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = create(request);
        // Then
        assertProblem(result, HttpStatus.CONFLICT, RoleErrorDescriptor.ALREADY_EXISTS);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y el rol actualizado cuando la solicitud es válida")
    void givenValidRequest_whenUpdate_thenReturns200Ok() {
        // Given
        RoleUpdateRequest request = RoleUpdateRequestTestData.aRequest()
                .permissions(List.of())
                .build();
        RoleResponse response = RoleResponseTestData.aResponse()
                .build();
        given(service.update(ID, request)).willReturn(response);
        // When
        MvcTestResult result = update(request);
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).update(ID, request);
    }

    @Test
    @DisplayName(value = "Devuelve 403 FORBIDDEN cuando el rol pertenece a usuarios equivalentes")
    void givenPeerRole_whenUpdate_thenReturns403Forbidden() {
        // Given
        RoleUpdateRequest request = RoleUpdateRequestTestData.aRequest()
                .build();
        AuthorizationException exception = new AuthorizationException(
                IamErrorDescriptor.PEER_MODIFICATION_FORBIDDEN);
        given(service.update(ID, request)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = update(request);
        // Then
        assertProblem(result, HttpStatus.FORBIDDEN, IamErrorDescriptor.PEER_MODIFICATION_FORBIDDEN);
        verify(service).update(ID, request);
    }

    @Test
    @DisplayName(value = "Devuelve 204 NO CONTENT cuando el rol se elimina")
    void givenExistingId_whenDelete_thenReturns204NoContent() {
        // When
        MvcTestResult result = mockMvcTester.delete()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        verify(service).delete(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el rol no puede eliminarse")
    void givenRoleWithUsers_whenDelete_thenReturns400BadRequest() {
        // Given
        BusinessRuleException exception = new BusinessRuleException(
                RoleErrorDescriptor.DELETE_FORBIDDEN);
        willThrow(exception).given(service).delete(ID);
        given(messageService.getMessage(exception.getMessage(), exception.getArguments()))
                .willReturn(exception.getMessage());
        // When
        MvcTestResult result = mockMvcTester.delete()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, RoleErrorDescriptor.DELETE_FORBIDDEN);
        verify(service).delete(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y la página de roles filtrada")
    void givenSearchParams_whenGetAll_thenReturns200AndPage() {
        // Given
        Page<RoleResponse> page = new PageImpl<>(List.of(RoleResponseTestData.aResponse().build()));
        given(service.getAll(any(RoleSearchRequest.class), any(Pageable.class))).willReturn(page);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param("search", "sample")
                .with(jwt())
                .exchange();
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .extractingPath("$.content[0].id")
                .isEqualTo(ID.toString());
        verify(service).getAll(any(RoleSearchRequest.class), any(Pageable.class));
    }

    private MvcTestResult create(RoleCreateRequest request) {
        return mockMvcTester.post()
                .uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(jwt())
                .exchange();
    }

    private MvcTestResult update(RoleUpdateRequest request) {
        return mockMvcTester.patch()
                .uri(BASE_URL + "/{id}", ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(jwt())
                .exchange();
    }

    private void givenMessage(BaseException exception) {
        given(messageService.getMessage(exception.getMessage()))
                .willReturn(exception.getMessage());
    }

    private void assertResponse(MvcTestResult result, HttpStatus status, RoleResponse response) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .convertTo(RoleResponse.class)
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
