package com.ddrissq.sigdosi.common.file.storage.integration;

import com.ddrissq.sigdosi.common.file.storage.model.StorageDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StoragePath;
import com.ddrissq.sigdosi.common.file.storage.model.StorageResource;
import com.ddrissq.sigdosi.common.file.storage.service.S3StorageServiceImpl;
import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.ImageContentTestData;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@RequiredArgsConstructor
@IntegrationTest
class S3StorageRollbackTest {

    private static final int TIMEOUT = 20_000;

    private final StorageService storageService;
    private final PlatformTransactionManager transactionManager;
    private final ApplicationEventPublisher eventPublisher;
    private final DmsRepository dmsRepository;
    private final Executor fileAsyncExecutor;

    @MockitoBean
    private S3Client s3Client;

    @MockitoBean
    private S3Presigner presigner;

    private TransactionTemplate transaction;

    @DynamicPropertySource
    static void s3Storage(DynamicPropertyRegistry registry) {
        registry.add("app.files.storage.type", () -> "s3");
        registry.add("app.files.storage.s3.bucket-name", () -> "sample-bucket");
    }

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
    }

    @Test
    @DisplayName(value = "Con S3, confirmar o guardar sin transacción no elimina nada")
    void givenCommitOrNoTransaction_whenSave_thenDeletesNothing() {
        // Given
        assertThat(storageService).isInstanceOf(S3StorageServiceImpl.class);
        long queued = queuedFileTasks();
        // When
        save();
        transaction.executeWithoutResult(status -> save());
        // Then
        assertThat(queuedFileTasks()).isEqualTo(queued);
    }

    @Test
    @DisplayName(value = "Con S3, un reemplazo confirmado elimina solo el objeto anterior")
    void givenReplacement_whenCommit_thenDeletesThePreviousObject() {
        // Given
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .willReturn(DeleteObjectsResponse.builder().build());
        String previous = save();
        // When
        transaction.executeWithoutResult(status -> replace(previous));
        // Then
        assertThat(deletedKeys()).containsExactly(previous);
    }

    @Test
    @DisplayName(value = "Con S3, un reemplazo revertido elimina solo el objeto nuevo")
    void givenReplacement_whenRollback_thenDeletesTheNewObject() {
        // Given
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .willReturn(DeleteObjectsResponse.builder().build());
        String previous = save();
        List<String> replacement = new ArrayList<>();
        // When
        transaction.executeWithoutResult(status -> {
            replacement.add(replace(previous));
            status.setRollbackOnly();
        });
        // Then
        assertThat(deletedKeys()).containsExactlyElementsOf(replacement);
    }

    @Test
    @DisplayName(value = "Con S3, un fallo durante el commit elimina el objeto nuevo")
    void givenFailingFlush_whenCommit_thenDeletesTheNewObject() {
        // Given
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .willReturn(DeleteObjectsResponse.builder().build());
        String name = "Sample " + UUID.randomUUID();
        dmsRepository.save(Dms.builder().name(name).build());
        List<String> saved = new ArrayList<>();
        // When + Then
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            saved.add(save());
            dmsRepository.save(Dms.builder().name(name).build());
        })).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(deletedKeys()).containsExactlyElementsOf(saved);
    }

    @Test
    @DisplayName(value = "Con S3, un fallo al eliminar no oculta el error que provocó la reversión")
    void givenFailingDeletion_whenRollback_thenKeepsTheOriginalError() {
        // Given
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .willThrow(S3Exception.builder().message("Fallo de S3 provocado por la prueba").build());
        IllegalStateException original = new IllegalStateException("Fallo provocado por la prueba");
        // When + Then
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            save();
            throw original;
        })).isSameAs(original);
        verify(s3Client, timeout(TIMEOUT)).deleteObjects(any(DeleteObjectsRequest.class));
    }

    private String save() {
        return storageService.save(
                new MockMultipartFile("image", ImageContentTestData.png()),
                StoragePath.forResource(StorageResource.HEALTH_FACILITIES, UUID.randomUUID()));
    }

    private String replace(String previous) {
        String replacement = save();
        eventPublisher.publishEvent(StorageDeletedEvent.builder()
                .path(previous)
                .build());
        return replacement;
    }

    private List<String> deletedKeys() {
        ArgumentCaptor<DeleteObjectsRequest> request = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3Client, timeout(TIMEOUT)).deleteObjects(request.capture());
        return request.getValue().delete().objects().stream()
                .map(ObjectIdentifier::key)
                .toList();
    }

    private long queuedFileTasks() {
        return ((ThreadPoolTaskExecutor) fileAsyncExecutor).getThreadPoolExecutor().getTaskCount();
    }

}
