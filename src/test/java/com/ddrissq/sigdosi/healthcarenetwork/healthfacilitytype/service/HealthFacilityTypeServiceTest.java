package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.service;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeSearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.error.HealthFacilityTypeErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.mapper.HealthFacilityTypeMapper;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.repository.HealthFacilityTypeRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeResponseTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestData;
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

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class HealthFacilityTypeServiceTest {

    @Mock
    private HealthFacilityTypeRepository repository;

    @Mock
    private HealthFacilityTypeMapper mapper;

    @InjectMocks
    private HealthFacilityTypeServiceImpl service;

    @Test
    @DisplayName(value = "Devuelve el tipo cuando el ID existe")
    void givenExistingId_whenGet_thenReturnsResponse() {
        // Given
        HealthFacilityType type = HealthFacilityTypeTestData.aType().build();
        HealthFacilityTypeResponse expected = HealthFacilityTypeResponseTestData.aResponse();
        given(repository.findById(ID)).willReturn(Optional.of(type));
        given(mapper.toResponse(type)).willReturn(expected);
        // When
        HealthFacilityTypeResponse response = service.get(ID);
        // Then
        assertThat(response).isEqualTo(expected);
        verify(repository).findById(ID);
        verify(mapper).toResponse(type);
    }

    @Test
    @DisplayName(value = "Rechaza la consulta de un tipo inexistente")
    void givenNonExistingId_whenGet_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.get(ID),
                ResourceNotFoundException.class, HealthFacilityTypeErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Crea el tipo comprobando el código sin espacios exteriores")
    void givenNewCode_whenCreate_thenSavesType() {
        // Given
        HealthFacilityTypeCreateRequest request = new HealthFacilityTypeCreateRequest(" " + CODE + " ", NAME);
        HealthFacilityType type = HealthFacilityTypeTestData.aType().build();
        HealthFacilityTypeResponse expected = HealthFacilityTypeResponseTestData.aResponse();
        given(mapper.toHealthFacilityType(request)).willReturn(type);
        given(repository.save(type)).willReturn(type);
        given(mapper.toResponse(type)).willReturn(expected);
        // When
        HealthFacilityTypeResponse response = service.create(request);
        // Then
        assertThat(response).isEqualTo(expected);
        verify(repository).existsByCodeIgnoreCase(CODE);
        verify(mapper).toHealthFacilityType(request);
        verify(repository).save(type);
        verify(mapper).toResponse(type);
    }

    @Test
    @DisplayName(value = "No crea un tipo con un código existente")
    void givenExistingCode_whenCreate_thenThrowsAlreadyExists() {
        // Given
        given(repository.existsByCodeIgnoreCase(CODE)).willReturn(true);
        // When + Then
        assertError(() -> service.create(new HealthFacilityTypeCreateRequest(CODE, NAME)),
                ResourceAlreadyExistsException.class, HealthFacilityTypeErrorDescriptor.ALREADY_EXISTS);
        verify(repository).existsByCodeIgnoreCase(CODE);
        verify(repository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Al omitir el código valida el actual excluyendo el propio tipo")
    void givenOmittedCode_whenUpdate_thenValidatesCurrentCode() {
        // Given
        HealthFacilityTypeUpdateRequest request = new HealthFacilityTypeUpdateRequest(null, DIFFERENT_NAME);
        HealthFacilityType type = HealthFacilityTypeTestData.aType().build();
        given(repository.findById(ID)).willReturn(Optional.of(type));
        // When
        service.update(ID, request);
        // Then
        verify(repository).findById(ID);
        verify(repository).existsByCodeIgnoreCaseAndIdNot(CODE, ID);
        verify(mapper).updateHealthFacilityType(request, type);
        verify(mapper).toResponse(type);
    }

    @Test
    @DisplayName(value = "No actualiza con el código de otro tipo")
    void givenCodeOfAnotherType_whenUpdate_thenThrowsAlreadyExists() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.of(HealthFacilityTypeTestData.aType().build()));
        given(repository.existsByCodeIgnoreCaseAndIdNot(DIFFERENT_CODE, ID)).willReturn(true);
        // When + Then
        assertError(() -> service.update(ID, new HealthFacilityTypeUpdateRequest(DIFFERENT_CODE, null)),
                ResourceAlreadyExistsException.class, HealthFacilityTypeErrorDescriptor.ALREADY_EXISTS);
        verify(repository).findById(ID);
        verify(repository).existsByCodeIgnoreCaseAndIdNot(DIFFERENT_CODE, ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "No actualiza un tipo inexistente")
    void givenNonExistingId_whenUpdate_thenThrowsNotFound() {
        // Given
        given(repository.findById(ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service.update(ID, new HealthFacilityTypeUpdateRequest(CODE, NAME)),
                ResourceNotFoundException.class, HealthFacilityTypeErrorDescriptor.NOT_FOUND);
        verify(repository).findById(ID);
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Devuelve la página de tipos que responde a la búsqueda")
    void givenSearch_whenGetAll_thenReturnsPage() {
        // Given
        Pageable pageable = PageRequest.of(0, 10);
        HealthFacilityType type = HealthFacilityTypeTestData.aType().build();
        HealthFacilityTypeResponse expected = HealthFacilityTypeResponseTestData.aResponse();
        given(repository.findAll(ArgumentMatchers.<Specification<HealthFacilityType>>any(), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(type), pageable, 1));
        given(mapper.toResponse(type)).willReturn(expected);
        // When
        Page<HealthFacilityTypeResponse> response = service.getAll(
                new HealthFacilityTypeSearchRequest(CODE), pageable);
        // Then
        assertThat(response.getContent()).containsExactly(expected);
        verify(repository).findAll(ArgumentMatchers.<Specification<HealthFacilityType>>any(), eq(pageable));
        verify(mapper).toResponse(type);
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
