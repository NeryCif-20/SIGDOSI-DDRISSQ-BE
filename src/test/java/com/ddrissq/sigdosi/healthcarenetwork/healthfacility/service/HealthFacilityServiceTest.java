package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.service;

import com.ddrissq.sigdosi.common.dto.Range;
import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDirectoryDeletedEvent;
import com.ddrissq.sigdosi.healthcarenetwork.community.error.CommunityErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.service.CommunityService;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityFiltersResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.error.HealthFacilityErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.mapper.HealthFacilityMapper;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityRanges;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.repository.HealthFacilityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityRequestTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityResponseTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.error.HealthFacilityTypeErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.service.HealthFacilityTypeService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestData;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class HealthFacilityServiceTest {

    private static final UUID COMMUNITY = CommunityTestConstants.ID;
    private static final UUID TYPE = HealthFacilityTypeTestConstants.ID;

    @Mock
    private HealthFacilityRepository repository;

    @Mock
    private HealthFacilityMapper mapper;

    @Mock
    private CommunityService communityService;

    @Mock
    private HealthFacilityTypeService healthFacilityTypeService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private HealthFacilityServiceImpl service;

    @Test
    @DisplayName(value = "Devuelve el establecimiento cuando el ID existe")
    void givenExistingId_whenGet_thenReturnsResponse() {
        // Given
        HealthFacility facility = HealthFacilityTestData.aHealthFacility().build();
        HealthFacilityResponse expected = HealthFacilityResponseTestData.aResponse();
        given(repository.findById(ID)).willReturn(Optional.of(facility));
        given(mapper.toResponse(facility)).willReturn(expected);
        // When
        HealthFacilityResponse response = service.get(ID);
        // Then
        assertThat(response).isEqualTo(expected);
        verify(repository).findById(ID);
        verify(mapper).toResponse(facility);
    }

    @Test
    @DisplayName(value = "Rechaza la consulta de un establecimiento inexistente")
    void givenNonExistingId_whenGet_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.get(ID),
                ResourceNotFoundException.class, HealthFacilityErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @ParameterizedTest
    @CsvSource(value = {"60.01", "60.00"})
    @DisplayName(value = "Crea cuando la huella y la expansión no superan el terreno, incluso si lo igualan")
    void givenAreasWithinTotal_whenCreate_thenSavesWithRelations(BigDecimal total) {
        // Given
        HealthFacilityCreateRequest request = createRequest().totalLandArea(total).build();
        Community community = community(COMMUNITY);
        HealthFacilityType type = type(TYPE);
        HealthFacility facility = HealthFacilityTestData.aHealthFacility().build();
        HealthFacilityResponse expected = HealthFacilityResponseTestData.aResponse();
        given(communityService.getByIdOrThrow(COMMUNITY)).willReturn(community);
        given(healthFacilityTypeService.getByIdOrThrow(TYPE)).willReturn(type);
        given(mapper.toHealthFacility(request)).willReturn(facility);
        given(repository.save(facility)).willReturn(facility);
        given(mapper.toResponse(facility)).willReturn(expected);
        // When
        HealthFacilityResponse response = service.create(request);
        // Then
        assertThat(response).isEqualTo(expected);
        assertThat(facility.getCommunity()).isSameAs(community);
        assertThat(facility.getType()).isSameAs(type);
        verify(communityService).getByIdOrThrow(COMMUNITY);
        verify(healthFacilityTypeService).getByIdOrThrow(TYPE);
        verify(mapper).toHealthFacility(request);
        verify(repository).save(facility);
        verify(mapper).toResponse(facility);
    }

    @Test
    @DisplayName(value = "No crea cuando la huella y la expansión superan el terreno total")
    void givenExceededArea_whenCreate_thenThrowsBusinessRule() {
        // Given
        HealthFacilityCreateRequest request = createRequest()
                .totalLandArea(new BigDecimal("59.99"))
                .build();
        given(communityService.getByIdOrThrow(COMMUNITY)).willReturn(community(COMMUNITY));
        given(healthFacilityTypeService.getByIdOrThrow(TYPE)).willReturn(type(TYPE));
        // When + Then
        assertError(() -> service.create(request),
                BusinessRuleException.class, HealthFacilityErrorDescriptor.TOTAL_LAND_AREA_EXCEEDED);
        verify(communityService).getByIdOrThrow(COMMUNITY);
        verify(healthFacilityTypeService).getByIdOrThrow(TYPE);
        verifyNoInteractions(repository, mapper);
    }

    @Test
    @DisplayName(value = "No crea cuando la comunidad no existe")
    void givenNonExistingCommunity_whenCreate_thenThrowsNotFound() {
        // Given
        given(communityService.getByIdOrThrow(COMMUNITY))
                .willThrow(new ResourceNotFoundException(CommunityErrorDescriptor.NOT_FOUND));
        // When + Then
        assertError(() -> service.create(createRequest().build()),
                ResourceNotFoundException.class, CommunityErrorDescriptor.NOT_FOUND);
        verify(communityService).getByIdOrThrow(COMMUNITY);
        verifyNoInteractions(healthFacilityTypeService, repository, mapper);
    }

    @Test
    @DisplayName(value = "No crea cuando el tipo no existe")
    void givenNonExistingType_whenCreate_thenThrowsNotFound() {
        // Given
        given(communityService.getByIdOrThrow(COMMUNITY)).willReturn(community(COMMUNITY));
        given(healthFacilityTypeService.getByIdOrThrow(TYPE))
                .willThrow(new ResourceNotFoundException(HealthFacilityTypeErrorDescriptor.NOT_FOUND));
        // When + Then
        assertError(() -> service.create(createRequest().build()),
                ResourceNotFoundException.class, HealthFacilityTypeErrorDescriptor.NOT_FOUND);
        verify(communityService).getByIdOrThrow(COMMUNITY);
        verify(healthFacilityTypeService).getByIdOrThrow(TYPE);
        verifyNoInteractions(repository, mapper);
    }

    @Test
    @DisplayName(value = "Al conservar las relaciones no vuelve a buscarlas")
    void givenNoRelationChanges_whenUpdate_thenKeepsRelations() {
        // Given
        HealthFacility facility = existing();
        Community community = facility.getCommunity();
        HealthFacilityType type = facility.getType();
        HealthFacilityUpdateRequest request = HealthFacilityRequestTestData.anUpdateRequest()
                .community(COMMUNITY)
                .build();
        given(repository.findById(ID)).willReturn(Optional.of(facility));
        // When
        service.update(ID, request);
        // Then
        assertThat(facility.getCommunity()).isSameAs(community);
        assertThat(facility.getType()).isSameAs(type);
        verify(repository).findById(ID);
        verify(mapper).updateHealthFacility(request, facility);
        verify(mapper).toResponse(facility);
        verifyNoInteractions(communityService, healthFacilityTypeService);
    }

    @Test
    @DisplayName(value = "Cambia la comunidad y el tipo cuando se envían otros")
    void givenOtherRelations_whenUpdate_thenReplacesThem() {
        // Given
        HealthFacility facility = existing();
        Community community = community(CommunityTestConstants.DIFFERENT_ID);
        HealthFacilityType type = type(HealthFacilityTypeTestConstants.DIFFERENT_ID);
        given(repository.findById(ID)).willReturn(Optional.of(facility));
        given(communityService.getByIdOrThrow(community.getId())).willReturn(community);
        given(healthFacilityTypeService.getByIdOrThrow(type.getId())).willReturn(type);
        // When
        service.update(ID, HealthFacilityRequestTestData.anUpdateRequest()
                .community(community.getId())
                .type(type.getId())
                .build());
        // Then
        assertThat(facility.getCommunity()).isSameAs(community);
        assertThat(facility.getType()).isSameAs(type);
        verify(repository).findById(ID);
        verify(communityService).getByIdOrThrow(community.getId());
        verify(healthFacilityTypeService).getByIdOrThrow(type.getId());
    }

    @ParameterizedTest
    @CsvSource(value = {"59.99, ,", ", 90.01,", ", , 50.01"})
    @DisplayName(value = "Valida las áreas combinando las enviadas con las guardadas")
    void givenPartialAreasExceedingTotal_whenUpdate_thenThrowsBusinessRule(
            BigDecimal total,
            BigDecimal footprint,
            BigDecimal expansion) {
        // Given
        given(repository.findById(ID)).willReturn(Optional.of(existing()));
        HealthFacilityUpdateRequest request = HealthFacilityRequestTestData.anUpdateRequest()
                .totalLandArea(total)
                .buildingFootprint(footprint)
                .availableExpansionArea(expansion)
                .build();
        // When + Then
        assertError(() -> service.update(ID, request),
                BusinessRuleException.class, HealthFacilityErrorDescriptor.TOTAL_LAND_AREA_EXCEEDED);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "No actualiza un establecimiento inexistente")
    void givenNonExistingId_whenUpdate_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.update(ID, HealthFacilityRequestTestData.anUpdateRequest().build()),
                ResourceNotFoundException.class, HealthFacilityErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper, communityService, healthFacilityTypeService);
    }

    @Test
    @DisplayName(value = "Elimina el establecimiento y solicita borrar su carpeta de archivos")
    void givenExistingId_whenDelete_thenDeletesAndPublishesDirectoryEvent() {
        // Given
        HealthFacility facility = existing();
        given(repository.findById(ID)).willReturn(Optional.of(facility));
        ArgumentCaptor<StorageDirectoryDeletedEvent> event =
                ArgumentCaptor.forClass(StorageDirectoryDeletedEvent.class);
        // When
        service.delete(ID);
        // Then
        verify(repository).findById(ID);
        verify(repository).delete(facility);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue().path().buildPath()).isEqualTo("HEALTH_FACILITIES/" + ID);
    }

    @Test
    @DisplayName(value = "No elimina ni publica eventos cuando el establecimiento no existe")
    void givenNonExistingId_whenDelete_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.delete(ID),
                ResourceNotFoundException.class, HealthFacilityErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verify(repository, never()).delete(any(HealthFacility.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName(value = "Devuelve la página de establecimientos que responde a los filtros")
    void givenFilters_whenGetAll_thenReturnsPage() {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        HealthFacility facility = HealthFacilityTestData.aHealthFacility().build();
        HealthFacilityResponse expected = HealthFacilityResponseTestData.aResponse();
        given(repository.findAll(ArgumentMatchers.<Specification<HealthFacility>>any(), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(facility), pageable, 1));
        given(mapper.toResponse(facility)).willReturn(expected);
        // When
        Page<HealthFacilityResponse> response = service.getAll(
                HealthFacilityRequestTestData.anEmptySearchRequest(), pageable);
        // Then
        assertThat(response.getContent()).containsExactly(expected);
        verify(repository).findAll(ArgumentMatchers.<Specification<HealthFacility>>any(), eq(pageable));
        verify(mapper).toResponse(facility);
    }

    @Test
    @DisplayName(value = "Construye cada rango con sus propios límites")
    void givenRanges_whenGetFilters_thenReturnsEachRange() {
        // Given
        given(repository.findHealthFacilitiesRanges()).willReturn(HealthFacilityRanges.builder()
                .minTotalLandArea(new BigDecimal("1"))
                .maxTotalLandArea(new BigDecimal("2"))
                .minBuildingFootprint(new BigDecimal("3"))
                .maxBuildingFootprint(new BigDecimal("4"))
                .minAvailableExpansionArea(new BigDecimal("5"))
                .maxAvailableExpansionArea(new BigDecimal("6"))
                .build());
        // When
        HealthFacilityFiltersResponse response = service.getFilters();
        // Then
        assertThat(response.totalLandArea()).isEqualTo(new Range<>(new BigDecimal("1"), new BigDecimal("2")));
        assertThat(response.buildingFootprint()).isEqualTo(new Range<>(new BigDecimal("3"), new BigDecimal("4")));
        assertThat(response.availableExpansionArea())
                .isEqualTo(new Range<>(new BigDecimal("5"), new BigDecimal("6")));
        verify(repository).findHealthFacilitiesRanges();
    }

    @Test
    @DisplayName(value = "Obtiene con bloqueo el establecimiento que va a recibir una imagen")
    void givenExistingId_whenGetByIdForImage_thenUsesLockingQuery() {
        // Given
        HealthFacility facility = existing();
        given(repository.findByIdForImage(ID)).willReturn(Optional.of(facility));
        // When
        HealthFacility result = service.getByIdForImageOrThrow(ID);
        // Then
        assertThat(result).isSameAs(facility);
        verify(repository).findByIdForImage(ID);
    }

    @Test
    @DisplayName(value = "Rechaza recibir imágenes para un establecimiento inexistente")
    void givenNonExistingId_whenGetByIdForImage_thenThrowsNotFound() {
        // Given
        given(repository.findByIdForImage(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.getByIdForImageOrThrow(ID),
                ResourceNotFoundException.class, HealthFacilityErrorDescriptor.NOT_FOUND);
        verify(repository).findByIdForImage(ID);
    }

    private HealthFacilityRequestTestData.CreateRequestBuilder createRequest() {
        return HealthFacilityRequestTestData.aCreateRequest()
                .community(COMMUNITY)
                .type(TYPE);
    }

    private HealthFacility existing() {
        return HealthFacilityTestData.aHealthFacility()
                .community(community(COMMUNITY))
                .type(type(TYPE))
                .build();
    }

    private Community community(UUID id) {
        Community community = CommunityTestData.aCommunity().build();
        community.setId(id);
        return community;
    }

    private HealthFacilityType type(UUID id) {
        HealthFacilityType type = HealthFacilityTypeTestData.aType().build();
        type.setId(id);
        return type;
    }

    private void assertError(
            ThrowingCallable call,
            Class<? extends Throwable> type,
            ErrorDescriptor descriptor) {
        assertThatThrownBy(call)
                .isInstanceOf(type)
                .hasMessage(descriptor.messageKey())
                .hasFieldOrPropertyWithValue("title", descriptor.titleKey())
                .hasFieldOrPropertyWithValue("code", descriptor.code());
    }

}
