package com.ddrissq.sigdosi.healthcarenetwork.community.service;

import com.ddrissq.sigdosi.common.dto.Range;
import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityFiltersResponse;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityResponse;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunitySearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.community.error.CommunityErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.community.mapper.CommunityMapper;
import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.model.CommunityRanges;
import com.ddrissq.sigdosi.healthcarenetwork.community.repository.CommunityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityRequestTestData;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityResponseTestData;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.error.RissErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.service.RissService;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class CommunityServiceTest {

    @Mock
    private CommunityRepository repository;

    @Mock
    private CommunityMapper mapper;

    @Mock
    private RissService rissService;

    @InjectMocks
    private CommunityServiceImpl service;

    @Test
    @DisplayName(value = "Devuelve la comunidad cuando el ID existe")
    void givenExistingId_whenGet_thenReturnsResponse() {
        // Given
        Community community = CommunityTestData.aCommunity().build();
        CommunityResponse expected = CommunityResponseTestData.aResponse().build();
        given(repository.findById(ID)).willReturn(Optional.of(community));
        given(mapper.toResponse(community)).willReturn(expected);
        // When
        CommunityResponse response = service.get(ID);
        // Then
        assertThat(response).isEqualTo(expected);
        verify(repository).findById(ID);
        verify(mapper).toResponse(community);
    }

    @Test
    @DisplayName(value = "Rechaza la consulta de una comunidad inexistente")
    void givenNonExistingId_whenGet_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.get(ID), ResourceNotFoundException.class, CommunityErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Crea la comunidad asignándole su RISS")
    void givenNewCommunity_whenCreate_thenSavesCommunityWithRiss() {
        // Given
        CommunityCreateRequest request = CommunityRequestTestData.aCreateRequest(RissTestConstants.ID);
        Riss riss = riss(RissTestConstants.ID);
        Community community = CommunityTestData.aCommunity().build();
        CommunityResponse expected = CommunityResponseTestData.aResponse().build();
        given(rissService.getByIdOrThrow(RissTestConstants.ID)).willReturn(riss);
        given(mapper.toCommunity(request)).willReturn(community);
        given(repository.save(community)).willReturn(community);
        given(mapper.toResponse(community)).willReturn(expected);
        // When
        CommunityResponse response = service.create(request);
        // Then
        assertThat(response).isEqualTo(expected);
        assertThat(community.getRiss()).isSameAs(riss);
        verify(rissService).getByIdOrThrow(RissTestConstants.ID);
        verify(repository).existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCase(
                RissTestConstants.ID, NAME, TERRITORY, SECTOR);
        verify(mapper).toCommunity(request);
        verify(repository).save(community);
        verify(mapper).toResponse(community);
    }

    @Test
    @DisplayName(value = "No crea la comunidad cuando la RISS no existe")
    void givenNonExistingRiss_whenCreate_thenThrowsNotFound() {
        // Given
        given(rissService.getByIdOrThrow(RissTestConstants.ID))
                .willThrow(new ResourceNotFoundException(RissErrorDescriptor.NOT_FOUND));
        // When + Then
        assertError(() -> service.create(CommunityRequestTestData.aCreateRequest(RissTestConstants.ID)),
                ResourceNotFoundException.class, RissErrorDescriptor.NOT_FOUND);
        verify(rissService).getByIdOrThrow(RissTestConstants.ID);
        verifyNoInteractions(repository, mapper);
    }

    @Test
    @DisplayName(value = "No crea una comunidad repetida")
    void givenExistingCommunity_whenCreate_thenThrowsAlreadyExists() {
        // Given
        given(rissService.getByIdOrThrow(RissTestConstants.ID)).willReturn(riss(RissTestConstants.ID));
        given(repository.existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCase(
                RissTestConstants.ID, NAME, TERRITORY, SECTOR)).willReturn(true);
        // When + Then
        assertError(() -> service.create(CommunityRequestTestData.aCreateRequest(RissTestConstants.ID)),
                ResourceAlreadyExistsException.class, CommunityErrorDescriptor.ALREADY_EXISTS);
        verify(rissService).getByIdOrThrow(RissTestConstants.ID);
        verify(repository).existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCase(
                RissTestConstants.ID, NAME, TERRITORY, SECTOR);
        verify(repository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Al omitir campos valida los actuales excluyendo la propia comunidad")
    void givenEmptyRequest_whenUpdate_thenValidatesCurrentValues() {
        // Given
        CommunityUpdateRequest request = CommunityRequestTestData.anEmptyUpdateRequest();
        Riss riss = riss(RissTestConstants.ID);
        Community community = community(riss);
        given(repository.findById(ID)).willReturn(Optional.of(community));
        // When
        service.update(ID, request);
        // Then
        assertThat(community.getRiss()).isSameAs(riss);
        verify(repository).findById(ID);
        verify(repository).existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCaseAndIdNot(
                RissTestConstants.ID, NAME, TERRITORY, SECTOR, ID);
        verify(mapper).updateCommunity(request, community);
        verifyNoInteractions(rissService);
    }

    @Test
    @DisplayName(value = "No mueve la comunidad a una RISS donde ya existe")
    void givenDuplicateInTargetRiss_whenUpdate_thenThrowsAlreadyExists() {
        // Given
        Riss current = riss(RissTestConstants.ID);
        Community community = community(current);
        given(repository.findById(ID)).willReturn(Optional.of(community));
        given(rissService.getByIdOrThrow(RissTestConstants.DIFFERENT_ID))
                .willReturn(riss(RissTestConstants.DIFFERENT_ID));
        given(repository.existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCaseAndIdNot(
                RissTestConstants.DIFFERENT_ID, NAME, TERRITORY, SECTOR, ID)).willReturn(true);
        // When + Then
        assertError(() -> service.update(ID,
                        new CommunityUpdateRequest(RissTestConstants.DIFFERENT_ID, null, null, null, null)),
                ResourceAlreadyExistsException.class, CommunityErrorDescriptor.ALREADY_EXISTS);
        assertThat(community.getRiss()).isSameAs(current);
        verify(repository).findById(ID);
        verify(rissService).getByIdOrThrow(RissTestConstants.DIFFERENT_ID);
        verify(repository).existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCaseAndIdNot(
                RissTestConstants.DIFFERENT_ID, NAME, TERRITORY, SECTOR, ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "No actualiza una comunidad inexistente")
    void givenNonExistingId_whenUpdate_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.update(ID, CommunityRequestTestData.anEmptyUpdateRequest()),
                ResourceNotFoundException.class, CommunityErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(rissService, mapper);
    }

    @Test
    @DisplayName(value = "Devuelve la página de comunidades que responde a los filtros")
    void givenFilters_whenGetAll_thenReturnsPage() {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        Community community = CommunityTestData.aCommunity().build();
        CommunityResponse expected = CommunityResponseTestData.aResponse().build();
        given(repository.findAll(ArgumentMatchers.<Specification<Community>>any(), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(community), pageable, 1));
        given(mapper.toResponse(community)).willReturn(expected);
        // When
        Page<CommunityResponse> response = service.getAll(
                new CommunitySearchRequest(NAME, TERRITORY, SECTOR, null, null, null, null), pageable);
        // Then
        assertThat(response.getContent()).containsExactly(expected);
        verify(repository).findAll(ArgumentMatchers.<Specification<Community>>any(), eq(pageable));
        verify(mapper).toResponse(community);
    }

    @Test
    @DisplayName(value = "Construye el rango de población a partir de los datos")
    void givenRanges_whenGetFilters_thenReturnsPopulationRange() {
        // Given
        given(repository.findCommunityRanges())
                .willReturn(new CommunityRanges(POPULATION, DIFFERENT_POPULATION));
        // When
        CommunityFiltersResponse response = service.getFilters();
        // Then
        assertThat(response.population()).isEqualTo(new Range<>(POPULATION, DIFFERENT_POPULATION));
        verify(repository).findCommunityRanges();
    }

    private Riss riss(UUID id) {
        Riss riss = RissTestData.aRiss().build();
        riss.setId(id);
        return riss;
    }

    private Community community(Riss riss) {
        return CommunityTestData.aCommunity()
                .riss(riss)
                .build();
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
