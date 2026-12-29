package com.ddrissq.sigdosi.healthcarenetwork.dms.service;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsResponse;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsSearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.error.DmsErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.dms.mapper.DmsMapper;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsResponseTestData;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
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

import static com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class DmsServiceTest {

    @Mock
    private DmsRepository repository;

    @Mock
    private DmsMapper mapper;

    @InjectMocks
    private DmsServiceImpl service;

    @Test
    @DisplayName(value = "Devuelve el DMS cuando el ID existe")
    void givenExistingId_whenGet_thenReturnsResponse() {
        // Given
        Dms dms = DmsTestData.aDms().build();
        DmsResponse expected = DmsResponseTestData.aResponse();
        given(repository.findById(ID)).willReturn(Optional.of(dms));
        given(mapper.toResponse(dms)).willReturn(expected);
        // When
        DmsResponse response = service.get(ID);
        // Then
        assertThat(response).isEqualTo(expected);
        verify(repository).findById(ID);
        verify(mapper).toResponse(dms);
    }

    @Test
    @DisplayName(value = "Rechaza la consulta de un DMS inexistente")
    void givenNonExistingId_whenGet_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.get(ID), ResourceNotFoundException.class, DmsErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Crea el DMS comprobando el nombre ya normalizado")
    void givenNewName_whenCreate_thenSavesDms() {
        // Given
        DmsCreateRequest request = new DmsCreateRequest("  sample dms ");
        Dms dms = DmsTestData.aDms().build();
        DmsResponse expected = DmsResponseTestData.aResponse();
        given(repository.existsByNameIgnoreCase("Sample dms")).willReturn(false);
        given(mapper.toDms(request)).willReturn(dms);
        given(repository.save(dms)).willReturn(dms);
        given(mapper.toResponse(dms)).willReturn(expected);
        // When
        DmsResponse response = service.create(request);
        // Then
        assertThat(response).isEqualTo(expected);
        verify(repository).existsByNameIgnoreCase("Sample dms");
        verify(mapper).toDms(request);
        verify(repository).save(dms);
        verify(mapper).toResponse(dms);
    }

    @Test
    @DisplayName(value = "No crea un DMS con un nombre existente")
    void givenExistingName_whenCreate_thenThrowsAlreadyExists() {
        // Given
        given(repository.existsByNameIgnoreCase(NAME)).willReturn(true);
        // When + Then
        assertError(() -> service.create(new DmsCreateRequest(NAME)),
                ResourceAlreadyExistsException.class, DmsErrorDescriptor.ALREADY_EXISTS);
        verify(repository).existsByNameIgnoreCase(NAME);
        verify(repository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Al omitir el nombre valida el actual excluyendo el propio DMS")
    void givenOmittedName_whenUpdate_thenValidatesCurrentNameExcludingItself() {
        // Given
        DmsUpdateRequest request = new DmsUpdateRequest(null);
        Dms dms = DmsTestData.aDms().build();
        DmsResponse expected = DmsResponseTestData.aResponse();
        given(repository.findById(ID)).willReturn(Optional.of(dms));
        given(repository.existsByNameIgnoreCaseAndIdNot(NAME, ID)).willReturn(false);
        given(mapper.toResponse(dms)).willReturn(expected);
        // When
        DmsResponse response = service.update(ID, request);
        // Then
        assertThat(response).isEqualTo(expected);
        verify(repository).findById(ID);
        verify(repository).existsByNameIgnoreCaseAndIdNot(NAME, ID);
        verify(mapper).updateDms(request, dms);
        verify(mapper).toResponse(dms);
    }

    @Test
    @DisplayName(value = "No actualiza con el nombre de otro DMS")
    void givenNameOfAnotherDms_whenUpdate_thenThrowsAlreadyExists() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.of(DmsTestData.aDms().build()));
        given(repository.existsByNameIgnoreCaseAndIdNot(DIFFERENT_NAME, ID)).willReturn(true);
        // When + Then
        assertError(() -> service.update(ID, new DmsUpdateRequest(DIFFERENT_NAME)),
                ResourceAlreadyExistsException.class, DmsErrorDescriptor.ALREADY_EXISTS);
        verify(repository).findById(ID);
        verify(repository).existsByNameIgnoreCaseAndIdNot(DIFFERENT_NAME, ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "No actualiza un DMS inexistente")
    void givenNonExistingId_whenUpdate_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.update(ID, new DmsUpdateRequest(NAME)),
                ResourceNotFoundException.class, DmsErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Devuelve la página de DMS que responde a la búsqueda")
    void givenSearch_whenGetAll_thenReturnsPage() {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        Dms dms = DmsTestData.aDms().build();
        DmsResponse expected = DmsResponseTestData.aResponse();
        given(repository.findAll(ArgumentMatchers.<Specification<Dms>>any(), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(dms), pageable, 1));
        given(mapper.toResponse(dms)).willReturn(expected);
        // When
        Page<DmsResponse> response = service.getAll(new DmsSearchRequest(NAME), pageable);
        // Then
        assertThat(response.getContent()).containsExactly(expected);
        verify(repository).findAll(ArgumentMatchers.<Specification<Dms>>any(), eq(pageable));
        verify(mapper).toResponse(dms);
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
