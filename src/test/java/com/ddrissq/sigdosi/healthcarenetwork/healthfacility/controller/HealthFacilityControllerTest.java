package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.controller;

import com.ddrissq.sigdosi.common.dto.Range;
import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.error.HttpErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.configuration.ApplicationJacksonConfiguration;
import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityFiltersResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilitySearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.error.HealthFacilityErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityStatus;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.PropertyStatus;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.PropertyTenure;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.service.HealthFacilityService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityRequestTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityResponseTestData;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@RequiredArgsConstructor
@WebMvcTest(controllers = HealthFacilityController.class)
@Import(value = ApplicationJacksonConfiguration.class)
class HealthFacilityControllerTest {

    private static final String BASE_URL = "/v1/health-facilities";

    private final MockMvcTester mockMvcTester;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private ApplicationProperties applicationProperties;

    @MockitoBean
    private HealthFacilityService service;

    @Test
    @DisplayName(value = "Devuelve 200 OK y el establecimiento con su ubicación en GeoJSON")
    void givenExistingId_whenGet_thenReturns200AndFacility() {
        // Given
        HealthFacilityResponse response = HealthFacilityResponseTestData.aResponse();
        given(service.get(ID)).willReturn(response);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertResponse(result, HttpStatus.OK, response);
        assertThat(result).bodyJson().extractingPath("$.location.type").isEqualTo("Point");
        assertThat(result).bodyJson().extractingPath("$.location.coordinates[0]").isEqualTo(LONGITUDE);
        assertThat(result).bodyJson().extractingPath("$.location.coordinates[1]").isEqualTo(LATITUDE);
        verify(service).get(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 404 NOT FOUND cuando el establecimiento no existe")
    void givenNonExistingId_whenGet_thenReturns404NotFound() {
        // Given
        ResourceNotFoundException exception = new ResourceNotFoundException(
                HealthFacilityErrorDescriptor.NOT_FOUND);
        given(service.get(ID)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL + "/{id}", ID)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.NOT_FOUND, HealthFacilityErrorDescriptor.NOT_FOUND);
        verify(service).get(ID);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK con los rangos de áreas")
    void givenFacilities_whenGetFilters_thenReturns200AndRanges() {
        // Given
        HealthFacilityFiltersResponse response = HealthFacilityFiltersResponse.builder()
                .totalLandArea(new Range<>(EXPANSION_AREA, TOTAL_LAND_AREA))
                .buildingFootprint(new Range<>(BUILDING_FOOTPRINT, BUILDING_FOOTPRINT))
                .availableExpansionArea(new Range<>(EXPANSION_AREA, EXPANSION_AREA))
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
                .extractingPath("$.totalLandArea.max")
                .isEqualTo(TOTAL_LAND_AREA.doubleValue());
        verify(service).getFilters();
    }

    @Test
    @DisplayName(value = "Devuelve 201 CREATED y el establecimiento creado cuando los datos son válidos")
    void givenValidRequest_whenCreate_thenReturns201Created() {
        // Given
        HealthFacilityCreateRequest request = HealthFacilityRequestTestData.aCreateRequest().build();
        HealthFacilityResponse response = HealthFacilityResponseTestData.aResponse();
        given(service.create(request)).willReturn(response);
        // When
        MvcTestResult result = create(request);
        // Then
        assertResponse(result, HttpStatus.CREATED, response);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Admite crear sin notas ni ubicación")
    void givenOptionalFieldsOmitted_whenCreate_thenReturns201Created() {
        // Given
        HealthFacilityCreateRequest request = HealthFacilityRequestTestData.aCreateRequest()
                .notes(null)
                .location(null)
                .build();
        given(service.create(request)).willReturn(HealthFacilityResponseTestData.aResponse());
        // When
        MvcTestResult result = create(request);
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.CREATED)
                .hasContentType(MediaType.APPLICATION_JSON);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST señalando todos los campos obligatorios ausentes")
    void givenEmptyRequest_whenCreate_thenReturns400BadRequest() {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = create(HealthFacilityRequestTestData.emptyCreateRequest().build());
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        for (String field : List.of("community", "type", "isHeadquarters", "status", "totalLandArea",
                "buildingFootprint", "availableExpansionArea", "propertyTenure", "propertyStatus")) {
            assertThat(result).bodyJson().extractingPath("$.errors." + field).isNotNull();
        }
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "1.001", "100000000"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando un área es negativa o excede la precisión al crear")
    void givenInvalidArea_whenCreate_thenReturns400BadRequest(BigDecimal area) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = create(HealthFacilityRequestTestData.aCreateRequest()
                .totalLandArea(area)
                .build());
        // Then
        assertInvalidField(result, descriptor, "totalLandArea");
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando las notas están en blanco al crear")
    void givenBlankNotes_whenCreate_thenReturns400BadRequest(String notes) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = create(HealthFacilityRequestTestData.aCreateRequest()
                .notes(notes)
                .build());
        // Then
        assertInvalidField(result, descriptor, "notes");
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando la geometría no es un punto")
    void givenLineString_whenCreate_thenReturns400BadRequest() {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        Map<String, Object> body = Map.of("location", Map.of(
                "type", "LineString",
                "coordinates", List.of(List.of(0, 0), List.of(1, 1))));
        // When
        MvcTestResult result = exchangeCreate(objectMapper.writeValueAsString(body));
        // Then
        assertInvalidField(result, descriptor, "location");
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[200,0]", "[0,91]", "[1e400,0]", "[1,2,3]"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando las coordenadas no son válidas al crear")
    void givenInvalidCoordinates_whenCreate_thenReturns400BadRequest(String coordinates) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = exchangeCreate(
                "{\"location\":{\"type\":\"Point\",\"coordinates\":%s}}".formatted(coordinates));
        // Then
        assertInvalidField(result, descriptor, "location");
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el estado no es un valor admitido")
    void givenUnknownStatus_whenCreate_thenReturns400BadRequest() {
        // Given
        ErrorDescriptor descriptor = HttpErrorDescriptor.REQUEST_BODY_TYPE_MISMATCHED;
        given(messageService.getMessage(descriptor.messageKey(), "CLOSED", "status"))
                .willReturn(descriptor.messageKey());
        // When
        MvcTestResult result = exchangeCreate(objectMapper.writeValueAsString(Map.of("status", "CLOSED")));
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK al actualizar un solo campo")
    void givenPartialRequest_whenUpdate_thenReturns200Ok() {
        // Given
        HealthFacilityUpdateRequest request = HealthFacilityRequestTestData.anUpdateRequest()
                .notes("")
                .build();
        HealthFacilityResponse response = HealthFacilityResponseTestData.aResponse();
        given(service.update(ID, request)).willReturn(response);
        // When
        MvcTestResult result = update(request);
        // Then
        assertResponse(result, HttpStatus.OK, response);
        verify(service).update(ID, request);
    }

    @ParameterizedTest
    @ValueSource(strings = {"totalLandArea", "buildingFootprint", "availableExpansionArea"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando un área actualizada es negativa")
    void givenNegativeArea_whenUpdate_thenReturns400BadRequest(String field) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = mockMvcTester.patch()
                .uri(BASE_URL + "/{id}", ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(field, -1)))
                .with(jwt())
                .exchange();
        // Then
        assertInvalidField(result, descriptor, field);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando las áreas superan el terreno total")
    void givenExceededArea_whenCreate_thenReturns400BadRequest() {
        // Given
        HealthFacilityCreateRequest request = HealthFacilityRequestTestData.aCreateRequest().build();
        BusinessRuleException exception = new BusinessRuleException(
                HealthFacilityErrorDescriptor.TOTAL_LAND_AREA_EXCEEDED);
        given(service.create(request)).willThrow(exception);
        given(messageService.getMessage(exception.getMessage(), exception.getArguments()))
                .willReturn(exception.getMessage());
        // When
        MvcTestResult result = create(request);
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, HealthFacilityErrorDescriptor.TOTAL_LAND_AREA_EXCEEDED);
        verify(service).create(request);
    }

    @Test
    @DisplayName(value = "Devuelve 200 OK y pasa al servicio todos los filtros")
    void givenAllFilters_whenGetAll_thenPassesThemToTheService() {
        // Given
        HealthFacilitySearchRequest request = new HealthFacilitySearchRequest(
                Set.of(ID), Set.of(ID), Set.of(ID, DIFFERENT_ID), Set.of(ID), true,
                Set.of(HealthFacilityStatus.ACTIVE, HealthFacilityStatus.INACTIVE),
                EXPANSION_AREA, TOTAL_LAND_AREA,
                EXPANSION_AREA, TOTAL_LAND_AREA,
                EXPANSION_AREA, TOTAL_LAND_AREA,
                Set.of(PropertyTenure.OWN), Set.of(PropertyStatus.DONATED));
        Page<HealthFacilityResponse> page = new PageImpl<>(List.of(HealthFacilityResponseTestData.aResponse()));
        given(service.getAll(eq(request), any(Pageable.class))).willReturn(page);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param("dms", ID.toString())
                .param("riss", ID.toString())
                .param("communities", ID.toString(), DIFFERENT_ID.toString())
                .param("types", ID.toString())
                .param("isHeadquarters", "true")
                .param("statuses", "ACTIVE", "INACTIVE")
                .param("minTotalLandArea", EXPANSION_AREA.toString())
                .param("maxTotalLandArea", TOTAL_LAND_AREA.toString())
                .param("minBuildingFootprint", EXPANSION_AREA.toString())
                .param("maxBuildingFootprint", TOTAL_LAND_AREA.toString())
                .param("minAvailableExpansionArea", EXPANSION_AREA.toString())
                .param("maxAvailableExpansionArea", TOTAL_LAND_AREA.toString())
                .param("propertyTenures", "OWN")
                .param("propertyStatuses", "DONATED")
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
    @CsvSource(value = {
            "minTotalLandArea, maxTotalLandArea",
            "minBuildingFootprint, maxBuildingFootprint",
            "minAvailableExpansionArea, maxAvailableExpansionArea"})
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando el mínimo de un rango supera al máximo")
    void givenInvertedRange_whenGetAll_thenReturns400BadRequest(String min, String max) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param(min, "2")
                .param(max, "1")
                .with(jwt())
                .exchange();
        // Then
        assertInvalidField(result, descriptor, min);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Admite un rango con el mínimo igual al máximo")
    void givenEqualBounds_whenGetAll_thenReturns200Ok() {
        // Given
        given(service.getAll(any(HealthFacilitySearchRequest.class), any(Pageable.class)))
                .willReturn(Page.empty());
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL)
                .param("minTotalLandArea", "1")
                .param("maxTotalLandArea", "1")
                .with(jwt())
                .exchange();
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON);
        verify(service).getAll(any(HealthFacilitySearchRequest.class), any(Pageable.class));
    }

    private MvcTestResult create(HealthFacilityCreateRequest request) {
        return exchangeCreate(objectMapper.writeValueAsString(request));
    }

    private MvcTestResult exchangeCreate(String body) {
        return mockMvcTester.post()
                .uri(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(jwt())
                .exchange();
    }

    private MvcTestResult update(HealthFacilityUpdateRequest request) {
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

    private void assertResponse(MvcTestResult result, HttpStatus status, HealthFacilityResponse response) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .convertTo(HealthFacilityResponse.class)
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
