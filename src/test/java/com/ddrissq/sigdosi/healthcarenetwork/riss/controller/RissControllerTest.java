package com.ddrissq.sigdosi.healthcarenetwork.riss.controller;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.error.HttpErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissResponse;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissSearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.riss.error.RissErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.riss.service.RissService;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissResponseTestData;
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
import java.util.Set;
import java.util.UUID;

import static com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@RequiredArgsConstructor
@WebMvcTest(controllers = RissController.class)
class RissControllerTest {

    private static final String BASE_URL = "/v1/riss";

    private final MockMvcTester mockMvcTester;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private RissService service;

    @Test
    @DisplayName(value = "Devuelve 200 OK y la RISS cuando el ID existe")
    void givenExistingId_whenGet_thenReturns200AndRiss() {
        // Given
        RissResponse response = RissResponseTestData.aResponse();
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
    @DisplayName(value = "Devuelve 404 NOT FOUND cuando la RISS no existe")
    void givenNonExistingId_whenGet_thenReturns404NotFound() {
        // Given
        ResourceNotFoundException exception = new ResourceNotFoundException(
                RissErrorDescriptor.NOT_FOUND);
        given(service.get(ID)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.NOT_FOUND, RissErrorDescriptor.NOT_FOUND);
        verify(service).get(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 201 CREATED y la RISS creada cuando los datos son válidos")
    void givenValidRequest_whenCreate_thenReturns201Created() {
        // Given
        RissCreateRequest request = new RissCreateRequest(ID, NAME);
        RissResponse response = RissResponseTestData.aResponse();
        given(service.create(request)).willReturn(response);
        // When
        MvcTestResult result = create(request);
        // Then
        assertResponse(result, HttpStatus.CREATED, response);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando faltan el DMS y el nombre")
    void givenMissingFields_whenCreate_thenReturns400BadRequest() {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = create(new RissCreateRequest(null, " "));
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        assertThat(result).bodyJson().extractingPath("$.errors.dms").isNotNull();
        assertThat(result).bodyJson().extractingPath("$.errors.name").isNotNull();
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 409 CONFLICT cuando el DMS ya tiene una RISS con ese nombre")
    void givenDuplicateName_whenCreate_thenReturns409Conflict() {
        // Given
        RissCreateRequest request = new RissCreateRequest(ID, NAME);
        ResourceAlreadyExistsException exception = new ResourceAlreadyExistsException(
                RissErrorDescriptor.ALREADY_EXISTS);
        given(service.create(request)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = create(request);
        // Then
        assertProblem(result, HttpStatus.CONFLICT, RissErrorDescriptor.ALREADY_EXISTS);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK al actualizar solo el DMS")
    void givenPartialRequest_whenUpdate_thenReturns200Ok() {
        // Given
        RissUpdateRequest request = new RissUpdateRequest(DIFFERENT_ID, null);
        RissResponse response = RissResponseTestData.aResponse();
        given(service.update(ID, request)).willReturn(response);
        // When
        MvcTestResult result = update(request);
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).update(ID, request);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el nombre enviado está en blanco")
    void givenBlankName_whenUpdate_thenReturns400BadRequest() {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = update(new RissUpdateRequest(null, " "));
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        assertThat(result).bodyJson().extractingPath("$.errors.name").isNotNull();
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y la página filtrada por varios DMS")
    void givenSeveralDms_whenGetAll_thenPassesThemToTheService() {
        // Given
        RissSearchRequest request = new RissSearchRequest("sample", Set.of(ID, DIFFERENT_ID));
        Page<RissResponse> page = new PageImpl<>(List.of(RissResponseTestData.aResponse()));
        given(service.getAll(eq(request), any(Pageable.class))).willReturn(page);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param("search", "sample")
                .param("dms", ID.toString(), DIFFERENT_ID.toString())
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

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el filtro de DMS no es un UUID")
    void givenInvalidDmsFilter_whenGetAll_thenReturns400BadRequest() {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param("dms", "no-es-uuid")
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        verifyNoInteractions(service);
    }

    private MvcTestResult create(RissCreateRequest request) {
        return mockMvcTester.post()
                .uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(jwt())
                .exchange();
    }

    private MvcTestResult update(RissUpdateRequest request) {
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

    private void assertResponse(MvcTestResult result, HttpStatus status, RissResponse response) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .convertTo(RissResponse.class)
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
