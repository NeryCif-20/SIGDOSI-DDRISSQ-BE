package com.ddrissq.sigdosi.healthcarenetwork.dms.controller;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.error.HttpErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsResponse;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsSearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.error.DmsErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.dms.service.DmsService;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsResponseTestData;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@RequiredArgsConstructor
@WebMvcTest(controllers = DmsController.class)
class DmsControllerTest {

    private static final String BASE_URL = "/v1/dms";

    private final MockMvcTester mockMvcTester;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private DmsService service;

    @Test
    @DisplayName(value = "Devuelve 200 OK y el DMS cuando el ID existe")
    void givenExistingId_whenGet_thenReturns200AndDms() {
        // Given
        DmsResponse response = DmsResponseTestData.aResponse();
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
    @DisplayName(value = "Devuelve 404 NOT FOUND cuando el DMS no existe")
    void givenNonExistingId_whenGet_thenReturns404NotFound() {
        // Given
        ResourceNotFoundException exception = new ResourceNotFoundException(
                DmsErrorDescriptor.NOT_FOUND);
        given(service.get(ID)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.NOT_FOUND, DmsErrorDescriptor.NOT_FOUND);
        verify(service).get(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el ID no es un UUID")
    void givenInvalidId_whenGet_thenReturns400BadRequest() {
        // Given
        String invalidId = "135135-315135";
        ErrorDescriptor descriptor = HttpErrorDescriptor.REQUEST_METHOD_ARGUMENT_TYPE_MISMATCHED;
        given(messageService.getMessage(descriptor.messageKey(), invalidId, "id"))
                .willReturn(descriptor.messageKey());
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", invalidId)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 201 CREATED y el DMS creado cuando los datos son válidos")
    void givenValidRequest_whenCreate_thenReturns201Created() {
        // Given
        DmsCreateRequest request = new DmsCreateRequest(NAME);
        DmsResponse response = DmsResponseTestData.aResponse();
        given(service.create(request)).willReturn(response);
        // When
        MvcTestResult result = create(request);
        // Then
        assertResponse(result, HttpStatus.CREATED, response);
        verify(service).create(request);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "123456789012345678901234567890123456789012345678901"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el nombre no es válido al crear")
    void givenInvalidName_whenCreate_thenReturns400BadRequest(String name) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = create(new DmsCreateRequest(name));
        // Then
        assertInvalidName(result, descriptor);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 409 CONFLICT cuando ya existe un DMS con el mismo nombre")
    void givenDuplicateName_whenCreate_thenReturns409Conflict() {
        // Given
        DmsCreateRequest request = new DmsCreateRequest(NAME);
        ResourceAlreadyExistsException exception = new ResourceAlreadyExistsException(
                DmsErrorDescriptor.ALREADY_EXISTS);
        given(service.create(request)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = create(request);
        // Then
        assertProblem(result, HttpStatus.CONFLICT, DmsErrorDescriptor.ALREADY_EXISTS);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y el DMS actualizado cuando la solicitud es válida")
    void givenValidRequest_whenUpdate_thenReturns200Ok() {
        // Given
        DmsUpdateRequest request = new DmsUpdateRequest(DIFFERENT_NAME);
        DmsResponse response = DmsResponseTestData.aResponse();
        given(service.update(ID, request)).willReturn(response);
        // When
        MvcTestResult result = update(request);
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).update(ID, request);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "123456789012345678901234567890123456789012345678901"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el nombre no es válido al actualizar")
    void givenInvalidName_whenUpdate_thenReturns400BadRequest(String name) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = update(new DmsUpdateRequest(name));
        // Then
        assertInvalidName(result, descriptor);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y la página de DMS con la búsqueda enviada")
    void givenSearch_whenGetAll_thenReturns200AndPage() {
        // Given
        DmsSearchRequest request = new DmsSearchRequest("sample");
        Page<DmsResponse> page = new PageImpl<>(List.of(DmsResponseTestData.aResponse()));
        given(service.getAll(eq(request), any(Pageable.class))).willReturn(page);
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
        verify(service).getAll(eq(request), any(Pageable.class));
    }

    private MvcTestResult create(DmsCreateRequest request) {
        return mockMvcTester.post()
                .uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(jwt())
                .exchange();
    }

    private MvcTestResult update(DmsUpdateRequest request) {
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

    private ErrorDescriptor givenValidationMessage() {
        ErrorDescriptor descriptor = HttpErrorDescriptor.REQUEST_VALIDATION_FAILED;
        given(messageService.getMessage(descriptor.messageKey()))
                .willReturn(descriptor.messageKey());
        return descriptor;
    }

    private void assertInvalidName(MvcTestResult result, ErrorDescriptor descriptor) {
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors.name")
                .isNotNull();
    }

    private void assertResponse(MvcTestResult result, HttpStatus status, DmsResponse response) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .convertTo(DmsResponse.class)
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
