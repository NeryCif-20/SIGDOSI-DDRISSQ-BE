package com.ddrissq.sigdosi.healthcarenetwork.community.controller;

import com.ddrissq.sigdosi.common.dto.Range;
import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.error.HttpErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityFiltersResponse;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityResponse;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunitySearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.community.error.CommunityErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.community.service.CommunityService;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityRequestTestData;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityResponseTestData;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import java.util.Set;

import static com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@RequiredArgsConstructor
@WebMvcTest(controllers = CommunityControler.class)
class CommunityControllerTest {

    private static final String BASE_URL = "/v1/communities";

    private final MockMvcTester mockMvcTester;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private ApplicationProperties applicationProperties;

    @MockitoBean
    private CommunityService service;

    @Test
    @DisplayName(value = "Devuelve 200 OK y la comunidad cuando el ID existe")
    void givenExistingId_whenGet_thenReturns200AndCommunity() {
        // Given
        CommunityResponse response = CommunityResponseTestData.aResponse().build();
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
    @DisplayName(value = "Devuelve 404 NOT FOUND cuando la comunidad no existe")
    void givenNonExistingId_whenGet_thenReturns404NotFound() {
        // Given
        ResourceNotFoundException exception = new ResourceNotFoundException(
                CommunityErrorDescriptor.NOT_FOUND);
        given(service.get(ID)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.NOT_FOUND, CommunityErrorDescriptor.NOT_FOUND);
        verify(service).get(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK con el rango de población")
    void givenCommunities_whenGetFilters_thenReturns200AndRanges() {
        // Given
        CommunityFiltersResponse response = CommunityFiltersResponse.builder()
                .population(new Range<>(POPULATION, DIFFERENT_POPULATION))
                .build();
        given(service.getFilters()).willReturn(response);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/filters")
                .with(jwt())
                .exchange();
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .extractingPath("$.population.max")
                .isEqualTo(DIFFERENT_POPULATION.intValue());
        verify(service).getFilters();
    }

    @Test
    @DisplayName(value = "Devuelve 201 CREATED y la comunidad creada cuando los datos son válidos")
    void givenValidRequest_whenCreate_thenReturns201Created() {
        // Given
        CommunityCreateRequest request = CommunityRequestTestData.aCreateRequest(ID);
        CommunityResponse response = CommunityResponseTestData.aResponse().build();
        given(service.create(request)).willReturn(response);
        // When
        MvcTestResult result = create(request);
        // Then
        assertResponse(result, HttpStatus.CREATED, response);
        verify(service).create(request);
    }

    @ParameterizedTest
    @CsvSource(value = {
            "' ', 1, A, 100, name",
            "Sample, 0, A, 100, territory",
            "Sample, -1, A, 100, territory",
            "Sample, 1, AB, 100, sector",
            "Sample, 1, 1, 100, sector",
            "Sample, 1, A, 0, population"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST señalando el campo inválido al crear")
    void givenInvalidField_whenCreate_thenReturns400BadRequest(
            String name,
            Short territory,
            String sector,
            Long population,
            String field) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = create(new CommunityCreateRequest(ID, name, territory, sector, population));
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        assertThat(result).bodyJson().extractingPath("$.errors." + field).isNotNull();
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 409 CONFLICT cuando la comunidad ya existe")
    void givenDuplicate_whenCreate_thenReturns409Conflict() {
        // Given
        CommunityCreateRequest request = CommunityRequestTestData.aCreateRequest(ID);
        ResourceAlreadyExistsException exception = new ResourceAlreadyExistsException(
                CommunityErrorDescriptor.ALREADY_EXISTS);
        given(service.create(request)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = create(request);
        // Then
        assertProblem(result, HttpStatus.CONFLICT, CommunityErrorDescriptor.ALREADY_EXISTS);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK al actualizar sin enviar ningún campo")
    void givenEmptyRequest_whenUpdate_thenReturns200Ok() {
        // Given
        CommunityUpdateRequest request = CommunityRequestTestData.anEmptyUpdateRequest();
        CommunityResponse response = CommunityResponseTestData.aResponse().build();
        given(service.update(ID, request)).willReturn(response);
        // When
        MvcTestResult result = update(request);
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).update(ID, request);
    }

    @ParameterizedTest
    @ValueSource(strings = {"AB", "1", ""})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el sector actualizado no es una letra")
    void givenInvalidSector_whenUpdate_thenReturns400BadRequest(String sector) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = update(new CommunityUpdateRequest(null, null, null, sector, null));
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        assertThat(result).bodyJson().extractingPath("$.errors.sector").isNotNull();
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y pasa al servicio todos los filtros")
    void givenAllFilters_whenGetAll_thenPassesThemToTheService() {
        // Given
        CommunitySearchRequest request = new CommunitySearchRequest(
                "sample", TERRITORY, SECTOR, POPULATION, DIFFERENT_POPULATION, Set.of(ID), Set.of(DIFFERENT_ID));
        Page<CommunityResponse> page = new PageImpl<>(List.of(CommunityResponseTestData.aResponse().build()));
        given(service.getAll(eq(request), any(Pageable.class))).willReturn(page);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param("search", "sample")
                .param("territory", TERRITORY.toString())
                .param("sector", SECTOR)
                .param("minPopulation", POPULATION.toString())
                .param("maxPopulation", DIFFERENT_POPULATION.toString())
                .param("dms", ID.toString())
                .param("riss", DIFFERENT_ID.toString())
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

    @ParameterizedTest
    @CsvSource(value = {"500, 100", "100, 100"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando la población mínima no es menor que la máxima")
    void givenInvalidPopulationRange_whenGetAll_thenReturns400BadRequest(String min, String max) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param("minPopulation", min)
                .param("maxPopulation", max)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        assertThat(result).bodyJson().extractingPath("$.errors.minPopulation").isNotNull();
        verifyNoInteractions(service);
    }

    private MvcTestResult create(CommunityCreateRequest request) {
        return mockMvcTester.post()
                .uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(jwt())
                .exchange();
    }

    private MvcTestResult update(CommunityUpdateRequest request) {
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

    private void assertResponse(MvcTestResult result, HttpStatus status, CommunityResponse response) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .convertTo(CommunityResponse.class)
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
