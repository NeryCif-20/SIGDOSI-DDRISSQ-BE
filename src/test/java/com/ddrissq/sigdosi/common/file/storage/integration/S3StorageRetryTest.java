package com.ddrissq.sigdosi.common.file.storage.integration;

import com.ddrissq.sigdosi.common.file.storage.model.StorageDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDirectoryDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StoragePath;
import com.ddrissq.sigdosi.common.file.storage.model.StorageResource;
import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.ImageContentTestData;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.aop.Advisor;
import org.springframework.aop.framework.Advised;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.scheduling.annotation.AsyncAnnotationAdvisor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Error;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.paginators.ListObjectsV2Iterable;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@RequiredArgsConstructor
@IntegrationTest
@DirtiesContext
class S3StorageRetryTest {

    private final StorageService storageService;
    private final PlatformTransactionManager transactionManager;
    private final ApplicationEventPublisher eventPublisher;
    private final Executor fileAsyncExecutor;

    @MockitoBean
    private S3Client s3Client;

    @MockitoBean
    private S3Presigner presigner;

    private final List<String> threads = new CopyOnWriteArrayList<>();

    private TransactionTemplate transaction;

    @DynamicPropertySource
    static void s3Storage(DynamicPropertyRegistry registry) {
        registry.add("app.files.storage.type", () -> "s3");
        registry.add("app.files.storage.s3.bucket-name", () -> "sample-bucket");
        registry.add("app.retry.storage.delay", () -> "10ms");
    }

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
    }

    static Stream<SdkException> temporaryFailures() {
        return Stream.of(connectionFailure(), serviceFailure(429), serviceFailure(500), serviceFailure(503));
    }

    static Stream<SdkException> permanentFailures() {
        return Stream.of(
                serviceFailure(403),
                serviceFailure(404),
                SdkClientException.create("Unable to load credentials"));
    }

    @Test
    @DisplayName(value = "El interceptor asíncrono envuelve al de reintentos")
    void givenStorageBean_whenInspected_thenAsyncRunsBeforeRetry() {
        // When
        Advisor[] advisors = ((Advised) storageService).getAdvisors();
        // Then
        assertThat(advisors).hasSize(2);
        assertThat(advisors[0]).isInstanceOf(AsyncAnnotationAdvisor.class);
        assertThat(advisors[1].getAdvice().getClass().getName()).contains("RetryAnnotation");
    }

    @ParameterizedTest
    @MethodSource(value = "temporaryFailures")
    @DisplayName(value = "Un fallo temporal en la compensación se reintenta sin ocultar el error original")
    void givenTemporaryFailure_whenRollback_thenRetriesUntilItSucceeds(SdkException failure) {
        // Given
        failingDeletions(2, failure);
        IllegalStateException original = new IllegalStateException("Fallo provocado por la prueba");
        // When + Then
        runAndAwait(() -> assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            save();
            throw original;
        })).isSameAs(original));
        verify(s3Client, times(3)).deleteObjects(any(DeleteObjectsRequest.class));
        assertThat(threads).hasSize(3).allMatch(thread -> thread.startsWith("Image-"));
    }

    @Test
    @DisplayName(value = "Un fallo persistente al borrar tras el commit se intenta cinco veces")
    void givenPersistentFailure_whenCommit_thenStopsAtTheMaximum() {
        // Given
        failingDeletions(Integer.MAX_VALUE, serviceFailure(503));
        // When
        runAndAwait(this::publishDeletion);
        // Then
        verify(s3Client, times(5)).deleteObjects(any(DeleteObjectsRequest.class));
    }

    @ParameterizedTest
    @MethodSource(value = "permanentFailures")
    @DisplayName(value = "Un fallo permanente de S3 no se reintenta")
    void givenPermanentFailure_whenCommit_thenDoesNotRetry(SdkException failure) {
        // Given
        failingDeletions(Integer.MAX_VALUE, failure);
        // When
        runAndAwait(this::publishDeletion);
        // Then
        verify(s3Client).deleteObjects(any(DeleteObjectsRequest.class));
    }

    @Test
    @DisplayName(value = "Los objetos que S3 informa sin eliminar se reintentan")
    void givenUndeletedObjects_whenCommit_thenRetries() {
        // Given
        DeleteObjectsResponse withErrors = DeleteObjectsResponse.builder()
                .errors(S3Error.builder().key("sample-key").code("InternalError").build())
                .build();
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .willReturn(withErrors, DeleteObjectsResponse.builder().build());
        // When
        runAndAwait(this::publishDeletion);
        // Then
        verify(s3Client, times(2)).deleteObjects(any(DeleteObjectsRequest.class));
    }

    @Test
    @DisplayName(value = "Un fallo temporal al listar una carpeta se reintenta")
    void givenTemporaryListingFailure_whenDeleteDirectory_thenRetries() {
        // Given
        given(s3Client.listObjectsV2Paginator(any(ListObjectsV2Request.class)))
                .willAnswer(invocation -> new ListObjectsV2Iterable(s3Client, invocation.getArgument(0)));
        given(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
                .willThrow(serviceFailure(503))
                .willReturn(ListObjectsV2Response.builder().build());
        // When
        runAndAwait(() -> transaction.executeWithoutResult(status -> eventPublisher.publishEvent(
                StorageDirectoryDeletedEvent.builder()
                        .path(directory())
                        .build())));
        // Then
        verify(s3Client, times(2)).listObjectsV2(any(ListObjectsV2Request.class));
    }

    private static SdkException connectionFailure() {
        return SdkClientException.create("Unable to execute HTTP request", new IOException("Connection reset"));
    }

    private static SdkException serviceFailure(int status) {
        return (SdkException) S3Exception.builder()
                .statusCode(status)
                .message("Fallo de S3 provocado por la prueba")
                .build();
    }

    private void failingDeletions(int failures, SdkException failure) {
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class))).willAnswer(invocation -> {
            threads.add(Thread.currentThread().getName());
            if (threads.size() <= failures) {
                throw failure;
            }
            return DeleteObjectsResponse.builder().build();
        });
    }

    private void save() {
        storageService.save(new MockMultipartFile("image", ImageContentTestData.png()), directory());
    }

    private StoragePath directory() {
        return StoragePath.forResource(StorageResource.HEALTH_FACILITIES, UUID.randomUUID());
    }

    private void publishDeletion() {
        transaction.executeWithoutResult(status -> eventPublisher.publishEvent(StorageDeletedEvent.builder()
                .path("sample-key")
                .build()));
    }

    /**
     * Every attempt runs inside the same asynchronous task, so its completion means there are no more retries.
     */
    private void runAndAwait(Runnable action) {
        ThreadPoolExecutor tasks = ((ThreadPoolTaskExecutor) fileAsyncExecutor).getThreadPoolExecutor();
        long completed = tasks.getCompletedTaskCount();
        action.run();
        Instant limit = Instant.now().plus(Duration.ofSeconds(20));
        while (tasks.getCompletedTaskCount() <= completed) {
            assertThat(Instant.now()).as("El borrado no terminó").isBefore(limit);
            Thread.onSpinWait();
        }
    }

}
