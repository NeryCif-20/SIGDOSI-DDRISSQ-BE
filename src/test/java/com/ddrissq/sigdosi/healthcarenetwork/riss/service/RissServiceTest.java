package com.ddrissq.sigdosi.healthcarenetwork.riss.service;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.healthcarenetwork.dms.error.DmsErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.service.DmsService;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissResponse;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissSearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.riss.error.RissErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.riss.mapper.RissMapper;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.repository.RissRepository;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissResponseTestData;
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
import java.util.Set;

import static com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class RissServiceTest {

    @Mock
    private RissRepository repository;

    @Mock
    private RissMapper mapper;

    @Mock
    private DmsService dmsService;

    @InjectMocks
    private RissServiceImpl service;

    @Test
    @DisplayName(value = "Devuelve la RISS cuando el ID existe")
    void givenExistingId_whenGet_thenReturnsResponse() {
        // Given
        Riss riss = RissTestData.aRiss().build();
        RissResponse expected = RissResponseTestData.aResponse();
        given(repository.findById(ID)).willReturn(Optional.of(riss));
        given(mapper.toResponse(riss)).willReturn(expected);
        // When
        RissResponse response = service.get(ID);
        // Then
        assertThat(response).isEqualTo(expected);
        verify(repository).findById(ID);
        verify(mapper).toResponse(riss);
    }

    @Test
    @DisplayName(value = "Rechaza la consulta de una RISS inexistente")
    void givenNonExistingId_whenGet_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.get(ID), ResourceNotFoundException.class, RissErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Crea la RISS asignándole su DMS")
    void givenNewName_whenCreate_thenSavesRissWithDms() {
        // Given
        RissCreateRequest request = new RissCreateRequest(DmsTestConstants.ID, "  " + NAME + " ");
        Dms dms = dms(DmsTestConstants.ID);
        Riss riss = RissTestData.aRiss().build();
        RissResponse expected = RissResponseTestData.aResponse();
        given(dmsService.getByIdOrThrow(DmsTestConstants.ID)).willReturn(dms);
        given(repository.existsByDmsIdAndNameIgnoreCase(DmsTestConstants.ID, NAME)).willReturn(false);
        given(mapper.toRiss(request)).willReturn(riss);
        given(repository.save(riss)).willReturn(riss);
        given(mapper.toResponse(riss)).willReturn(expected);
        // When
        RissResponse response = service.create(request);
        // Then
        assertThat(response).isEqualTo(expected);
        assertThat(riss.getDms()).isSameAs(dms);
        verify(dmsService).getByIdOrThrow(DmsTestConstants.ID);
        verify(repository).existsByDmsIdAndNameIgnoreCase(DmsTestConstants.ID, NAME);
        verify(mapper).toRiss(request);
        verify(repository).save(riss);
        verify(mapper).toResponse(riss);
    }

    @Test
    @DisplayName(value = "No crea la RISS cuando el DMS no existe")
    void givenNonExistingDms_whenCreate_thenThrowsNotFound() {
        // Given
        given(dmsService.getByIdOrThrow(DmsTestConstants.ID))
                .willThrow(new ResourceNotFoundException(DmsErrorDescriptor.NOT_FOUND));
        // When + Then
        assertError(() -> service.create(new RissCreateRequest(DmsTestConstants.ID, NAME)),
                ResourceNotFoundException.class, DmsErrorDescriptor.NOT_FOUND);
        verify(dmsService).getByIdOrThrow(DmsTestConstants.ID);
        verifyNoInteractions(repository, mapper);
    }

    @Test
    @DisplayName(value = "No crea dos RISS con el mismo nombre en un DMS")
    void givenExistingName_whenCreate_thenThrowsAlreadyExists() {
        // Given
        given(dmsService.getByIdOrThrow(DmsTestConstants.ID)).willReturn(dms(DmsTestConstants.ID));
        given(repository.existsByDmsIdAndNameIgnoreCase(DmsTestConstants.ID, NAME)).willReturn(true);
        // When + Then
        assertError(() -> service.create(new RissCreateRequest(DmsTestConstants.ID, NAME)),
                ResourceAlreadyExistsException.class, RissErrorDescriptor.ALREADY_EXISTS);
        verify(dmsService).getByIdOrThrow(DmsTestConstants.ID);
        verify(repository).existsByDmsIdAndNameIgnoreCase(DmsTestConstants.ID, NAME);
        verify(repository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Al conservar el DMS no vuelve a buscarlo y valida el nombre nuevo en él")
    void givenSameDms_whenUpdate_thenDoesNotResolveItAgain() {
        // Given
        RissUpdateRequest request = new RissUpdateRequest(DmsTestConstants.ID, DIFFERENT_NAME);
        Riss riss = riss(dms(DmsTestConstants.ID));
        given(repository.findById(ID)).willReturn(Optional.of(riss));
        // When
        service.update(ID, request);
        // Then
        verify(repository).findById(ID);
        verify(repository).existsByDmsIdAndNameIgnoreCaseAndIdNot(DmsTestConstants.ID, DIFFERENT_NAME, ID);
        verify(mapper).updateRiss(request, riss);
        verifyNoInteractions(dmsService);
    }

    @Test
    @DisplayName(value = "Mueve la RISS a otro DMS validando su nombre actual en el destino")
    void givenAnotherDms_whenUpdate_thenMovesRiss() {
        // Given
        Dms target = dms(DmsTestConstants.DIFFERENT_ID);
        Riss riss = riss(dms(DmsTestConstants.ID));
        given(repository.findById(ID)).willReturn(Optional.of(riss));
        given(dmsService.getByIdOrThrow(DmsTestConstants.DIFFERENT_ID)).willReturn(target);
        // When
        service.update(ID, new RissUpdateRequest(DmsTestConstants.DIFFERENT_ID, null));
        // Then
        assertThat(riss.getDms()).isSameAs(target);
        verify(repository).findById(ID);
        verify(dmsService).getByIdOrThrow(DmsTestConstants.DIFFERENT_ID);
        verify(repository).existsByDmsIdAndNameIgnoreCaseAndIdNot(DmsTestConstants.DIFFERENT_ID, NAME, ID);
    }

    @Test
    @DisplayName(value = "No mueve la RISS a un DMS que ya tiene ese nombre")
    void givenNameTakenInTargetDms_whenUpdate_thenThrowsAlreadyExists() {
        // Given
        Dms current = dms(DmsTestConstants.ID);
        Riss riss = riss(current);
        given(repository.findById(ID)).willReturn(Optional.of(riss));
        given(dmsService.getByIdOrThrow(DmsTestConstants.DIFFERENT_ID))
                .willReturn(dms(DmsTestConstants.DIFFERENT_ID));
        given(repository.existsByDmsIdAndNameIgnoreCaseAndIdNot(DmsTestConstants.DIFFERENT_ID, NAME, ID))
                .willReturn(true);
        // When + Then
        assertError(() -> service.update(ID, new RissUpdateRequest(DmsTestConstants.DIFFERENT_ID, null)),
                ResourceAlreadyExistsException.class, RissErrorDescriptor.ALREADY_EXISTS);
        assertThat(riss.getDms()).isSameAs(current);
        verify(repository).findById(ID);
        verify(dmsService).getByIdOrThrow(DmsTestConstants.DIFFERENT_ID);
        verify(repository).existsByDmsIdAndNameIgnoreCaseAndIdNot(DmsTestConstants.DIFFERENT_ID, NAME, ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "No actualiza una RISS inexistente")
    void givenNonExistingId_whenUpdate_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.update(ID, new RissUpdateRequest(null, NAME)),
                ResourceNotFoundException.class, RissErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(dmsService, mapper);
    }

    @Test
    @DisplayName(value = "Devuelve la página de RISS que responde a la búsqueda")
    void givenSearch_whenGetAll_thenReturnsPage() {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        Riss riss = RissTestData.aRiss().build();
        RissResponse expected = RissResponseTestData.aResponse();
        given(repository.findAll(ArgumentMatchers.<Specification<Riss>>any(), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(riss), pageable, 1));
        given(mapper.toResponse(riss)).willReturn(expected);
        // When
        Page<RissResponse> response = service.getAll(
                new RissSearchRequest(NAME, Set.of(DmsTestConstants.ID)), pageable);
        // Then
        assertThat(response.getContent()).containsExactly(expected);
        verify(repository).findAll(ArgumentMatchers.<Specification<Riss>>any(), eq(pageable));
        verify(mapper).toResponse(riss);
    }

    private Dms dms(java.util.UUID id) {
        Dms dms = DmsTestData.aDms().build();
        dms.setId(id);
        return dms;
    }

    private Riss riss(Dms dms) {
        return RissTestData.aRiss()
                .dms(dms)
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
