package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.controller;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.error.HttpErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeSearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.error.HealthFacilityTypeErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.service.HealthFacilityTypeService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeResponseTestData;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@RequiredArgsConstructor
@WebMvcTest(controllers = HealthFacilityTypeController.class)
class HealthFacilityTypeControllerTest {

    private static final String BASE_URL = "/v1/health-facility-types";

    private final MockMvcTester mockMvcTester;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private HealthFacilityTypeService service;

    @Test
    @DisplayName(value = "Devuelve 200 OK y el tipo cuando el ID existe")
    void givenExistingId_whenGet_thenReturns200AndType() {
        // Given
        HealthFacilityTypeResponse response = HealthFacilityTypeResponseTestData.aResponse();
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
    @DisplayName(value = "Devuelve 404 NOT FOUND cuando el tipo no existe")
    void givenNonExistingId_whenGet_thenReturns404NotFound() {
        // Given
        ResourceNotFoundException exception = new ResourceNotFoundException(
                HealthFacilityTypeErrorDescriptor.NOT_FOUND);
        given(service.get(ID)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.NOT_FOUND, HealthFacilityTypeErrorDescriptor.NOT_FOUND);
        verify(service).get(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 201 CREATED y el tipo creado cuando los datos son válidos")
    void givenValidRequest_whenCreate_thenReturns201Created() {
        // Given
        HealthFacilityTypeCreateRequest request = new HealthFacilityTypeCreateRequest(CODE, NAME);
        HealthFacilityTypeResponse response = HealthFacilityTypeResponseTestData.aResponse();
        given(service.create(request)).willReturn(response);
        // When
        MvcTestResult result = create(request);
        // Then
        assertResponse(result, HttpStatus.CREATED, response);
        verify(service).create(request);
    }

    @ParameterizedTest
    @CsvSource(value = {
            "' ', Sample, code",
            "ABCDEFGHIJK, Sample, code",
            "SMP, ' ', name",
            "SMP, abcdefghijklmnopqrstuvwxyz, name"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST señalando el campo inválido al crear")
    void givenInvalidField_whenCreate_thenReturns400BadRequest(String code, String name, String field) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = create(new HealthFacilityTypeCreateRequest(code, name));
        // Then
        assertInvalidField(result, descriptor, field);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 409 CONFLICT cuando el código ya existe")
    void givenDuplicateCode_whenCreate_thenReturns409Conflict() {
        // Given
        HealthFacilityTypeCreateRequest request = new HealthFacilityTypeCreateRequest(CODE, NAME);
        ResourceAlreadyExistsException exception = new ResourceAlreadyExistsException(
                HealthFacilityTypeErrorDescriptor.ALREADY_EXISTS);
        given(service.create(request)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = create(request);
        // Then
        assertProblem(result, HttpStatus.CONFLICT, HealthFacilityTypeErrorDescriptor.ALREADY_EXISTS);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK al actualizar solo el nombre")
    void givenPartialRequest_whenUpdate_thenReturns200Ok() {
        // Given
        HealthFacilityTypeUpdateRequest request = new HealthFacilityTypeUpdateRequest(null, DIFFERENT_NAME);
        HealthFacilityTypeResponse response = HealthFacilityTypeResponseTestData.aResponse();
        given(service.update(ID, request)).willReturn(response);
        // When
        MvcTestResult result = update(request);
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).update(ID, request);
    }

    @ParameterizedTest
    @CsvSource(value = {
            "'', , code",
            "ABCDEFGHIJK, , code",
            ", '', name",
            ", abcdefghijklmnopqrstuvwxyz, name"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando la actualización excede los límites de longitud")
    void givenInvalidLength_whenUpdate_thenReturns400BadRequest(String code, String name, String field) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = update(new HealthFacilityTypeUpdateRequest(code, name));
        // Then
        assertInvalidField(result, descriptor, field);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y la página de tipos con la búsqueda enviada")
    void givenSearch_whenGetAll_thenReturns200AndPage() {
        // Given
        HealthFacilityTypeSearchRequest request = new HealthFacilityTypeSearchRequest("smp");
        Page<HealthFacilityTypeResponse> page = new PageImpl<>(
                List.of(HealthFacilityTypeResponseTestData.aResponse()));
        given(service.getAll(eq(request), any(Pageable.class))).willReturn(page);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param("search", "smp")
                .with(jwt())
                .exchange();
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .extractingPath("$.content[0].code")
                .isEqualTo(CODE);
        verify(service).getAll(eq(request), any(Pageable.class));
    }

    private MvcTestResult create(HealthFacilityTypeCreateRequest request) {
        return mockMvcTester.post()
                .uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(jwt())
                .exchange();
    }

    private MvcTestResult update(HealthFacilityTypeUpdateRequest request) {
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

    private void assertInvalidField(MvcTestResult result, ErrorDescriptor descriptor, String field) {
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors." + field)
                .isNotNull();
    }

    private void assertResponse(MvcTestResult result, HttpStatus status, HealthFacilityTypeResponse response) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .convertTo(HealthFacilityTypeResponse.class)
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
