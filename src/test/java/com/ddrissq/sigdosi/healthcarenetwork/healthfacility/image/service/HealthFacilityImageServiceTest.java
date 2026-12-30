package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.service;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.storage.error.StorageErrorDescriptor;
import com.ddrissq.sigdosi.common.file.storage.exception.StorageOperationException;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StoragePath;
import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.error.HealthFacilityErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.configuration.HealthFacilityImageProperties;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.dto.HealthFacilityImageCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.dto.HealthFacilityImageResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.error.HealthFacilityImageErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.mapper.HealthFacilityImageMapper;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.model.HealthFacilityImage;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.repository.HealthFacilityImageRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.HealthFacilityImageTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.service.HealthFacilityService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestData;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.HealthFacilityImageTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class HealthFacilityImageServiceTest {

    private static final int LIMIT = 3;

    @Mock
    private HealthFacilityImageRepository repository;

    @Mock
    private HealthFacilityImageMapper mapper;

    @Mock
    private HealthFacilityService healthFacilityService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private StorageService storageService;

    @Mock
    private MultipartFile file;

    @Test
    @DisplayName(value = "Devuelve las imágenes del establecimiento existente")
    void givenImages_whenGet_thenReturnsResponses() {
        // Given
        HealthFacilityImage image = HealthFacilityImageTestData.anImage().build();
        HealthFacilityImageResponse expected = new HealthFacilityImageResponse(ID, PATH);
        given(repository.findByHealthFacilityId(FACILITY_ID)).willReturn(List.of(image));
        given(mapper.toResponse(image)).willReturn(expected);
        // When
        List<HealthFacilityImageResponse> response = service(LIMIT).get(FACILITY_ID);
        // Then
        assertThat(response).containsExactly(expected);
        verify(healthFacilityService).getByIdOrThrow(FACILITY_ID);
        verify(repository).findByHealthFacilityId(FACILITY_ID);
        verify(mapper).toResponse(image);
    }

    @Test
    @DisplayName(value = "No consulta imágenes de un establecimiento inexistente")
    void givenNonExistingFacility_whenGet_thenThrowsNotFound() {
        // Given
        given(healthFacilityService.getByIdOrThrow(FACILITY_ID))
                .willThrow(new ResourceNotFoundException(HealthFacilityErrorDescriptor.NOT_FOUND));
        // When + Then
        assertError(() -> service(LIMIT).get(FACILITY_ID),
                ResourceNotFoundException.class, HealthFacilityErrorDescriptor.NOT_FOUND);
        verify(healthFacilityService).getByIdOrThrow(FACILITY_ID);
        verifyNoInteractions(repository, mapper);
    }

    @Test
    @DisplayName(value = "Guarda el archivo en la carpeta del establecimiento cuando queda un cupo")
    void givenOneSlotLeft_whenCreate_thenStoresFileAndSaves() {
        // Given
        HealthFacility facility = HealthFacilityTestData.aHealthFacility().build();
        HealthFacilityImageResponse expected = new HealthFacilityImageResponse(ID, PATH);
        given(healthFacilityService.getLockedByIdOrThrow(FACILITY_ID)).willReturn(facility);
        given(repository.countByHealthFacilityId(FACILITY_ID)).willReturn(LIMIT - 1);
        given(storageService.save(eq(file), any(StoragePath.class))).willReturn(PATH);
        given(mapper.toResponse(any())).willReturn(expected);
        ArgumentCaptor<StoragePath> directory = ArgumentCaptor.forClass(StoragePath.class);
        ArgumentCaptor<HealthFacilityImage> saved = ArgumentCaptor.forClass(HealthFacilityImage.class);
        // When
        HealthFacilityImageResponse response = service(LIMIT).create(FACILITY_ID, request());
        // Then
        assertThat(response).isEqualTo(expected);
        verify(healthFacilityService).getLockedByIdOrThrow(FACILITY_ID);
        verify(repository).countByHealthFacilityId(FACILITY_ID);
        verify(storageService).save(eq(file), directory.capture());
        verify(repository).save(saved.capture());
        verify(mapper).toResponse(any());
        assertThat(directory.getValue().buildPath()).isEqualTo("HEALTH_FACILITIES/" + FACILITY_ID);
        assertThat(saved.getValue().getHealthFacility()).isSameAs(facility);
        assertThat(saved.getValue().getPath()).isEqualTo(PATH);
    }

    @ParameterizedTest
    @ValueSource(ints = {LIMIT, LIMIT + 1})
    @DisplayName(value = "No guarda nada cuando el límite ya se alcanzó o se superó")
    void givenFullFacility_whenCreate_thenThrowsLimitExceeded(int count) {
        // Given
        given(repository.countByHealthFacilityId(FACILITY_ID)).willReturn(count);
        // When + Then
        assertError(() -> service(LIMIT).create(FACILITY_ID, request()),
                BusinessRuleException.class, HealthFacilityImageErrorDescriptor.LIMIT_EXCEEDED);
        verify(repository).countByHealthFacilityId(FACILITY_ID);
        verify(repository, never()).save(any());
        verifyNoInteractions(storageService, mapper);
    }

    @Test
    @DisplayName(value = "Sin límite configurado admite hasta quince imágenes")
    void givenNoConfiguredLimit_whenCreate_thenAllowsFifteen() {
        // Given
        given(repository.countByHealthFacilityId(FACILITY_ID)).willReturn(14, 15);
        given(storageService.save(eq(file), any(StoragePath.class))).willReturn(PATH);
        HealthFacilityImageServiceImpl unconfigured = service(null);
        // When
        unconfigured.create(FACILITY_ID, request());
        // Then
        assertError(() -> unconfigured.create(FACILITY_ID, request()),
                BusinessRuleException.class, HealthFacilityImageErrorDescriptor.LIMIT_EXCEEDED);
        verify(repository, times(2)).countByHealthFacilityId(FACILITY_ID);
        verify(storageService).save(eq(file), any(StoragePath.class));
    }

    @Test
    @DisplayName(value = "No registra la imagen cuando el almacenamiento falla")
    void givenStorageFailure_whenCreate_thenDoesNotSave() {
        // Given
        given(storageService.save(eq(file), any(StoragePath.class)))
                .willThrow(new StorageOperationException(StorageErrorDescriptor.SAVE_FAILED));
        // When + Then
        assertError(() -> service(LIMIT).create(FACILITY_ID, request()),
                StorageOperationException.class, StorageErrorDescriptor.SAVE_FAILED);
        verify(storageService).save(eq(file), any(StoragePath.class));
        verify(repository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName(value = "Elimina la imagen y solicita borrar su archivo")
    void givenImageOfFacility_whenDelete_thenDeletesAndPublishesEvent() {
        // Given
        HealthFacilityImage image = HealthFacilityImageTestData.anImage().build();
        given(repository.findLockedByIdAndHealthFacilityId(ID, FACILITY_ID)).willReturn(Optional.of(image));
        ArgumentCaptor<StorageDeletedEvent> event = ArgumentCaptor.forClass(StorageDeletedEvent.class);
        // When
        service(LIMIT).delete(FACILITY_ID, ID);
        // Then
        verify(healthFacilityService).getByIdOrThrow(FACILITY_ID);
        verify(repository).findLockedByIdAndHealthFacilityId(ID, FACILITY_ID);
        verify(repository).delete(image);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue().paths()).containsExactly(PATH);
    }

    @Test
    @DisplayName(value = "No elimina una imagen que no pertenece al establecimiento")
    void givenImageOfAnotherFacility_whenDelete_thenThrowsNotFound() {
        // Given
        given(repository.findLockedByIdAndHealthFacilityId(ID, DIFFERENT_FACILITY_ID)).willReturn(Optional.empty());
        // When + Then
        assertError(() -> service(LIMIT).delete(DIFFERENT_FACILITY_ID, ID),
                ResourceNotFoundException.class, HealthFacilityImageErrorDescriptor.NOT_FOUND);
        verify(repository).findLockedByIdAndHealthFacilityId(ID, DIFFERENT_FACILITY_ID);
        verify(repository, never()).delete(any());
        verifyNoInteractions(eventPublisher);
    }

    private HealthFacilityImageServiceImpl service(Integer limit) {
        return new HealthFacilityImageServiceImpl(repository, mapper, healthFacilityService,
                new HealthFacilityImageProperties(limit), eventPublisher, storageService);
    }

    private HealthFacilityImageCreateRequest request() {
        return HealthFacilityImageCreateRequest.builder()
                .image(file)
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
