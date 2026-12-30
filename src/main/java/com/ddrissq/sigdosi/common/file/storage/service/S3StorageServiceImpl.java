package com.ddrissq.sigdosi.common.file.storage.service;

import com.ddrissq.sigdosi.common.file.configuration.FileProperties;
import com.ddrissq.sigdosi.common.file.storage.configuration.S3StorageProperties;
import com.ddrissq.sigdosi.common.file.storage.dto.FileAccessRequest;
import com.ddrissq.sigdosi.common.file.storage.dto.FileAccessResponse;
import com.ddrissq.sigdosi.common.file.storage.error.StorageErrorDescriptor;
import com.ddrissq.sigdosi.common.file.storage.exception.InternalStorageException;
import com.ddrissq.sigdosi.common.file.storage.exception.StorageOperationException;
import com.ddrissq.sigdosi.common.file.storage.model.FileDisposition;
import com.ddrissq.sigdosi.common.file.storage.model.StorageCreatedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDirectoryDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StoragePath;
import com.ddrissq.sigdosi.common.file.util.FileAnalyzer;
import com.ddrissq.sigdosi.common.util.UuidGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.mime.MimeTypeException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.io.IOException;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(value = "app.files.storage.type", havingValue = "s3")
@Component
public class S3StorageServiceImpl implements StorageService {

    private final S3Client s3Client;
    private final S3Presigner presigner;
    private final S3StorageProperties props;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public String save(MultipartFile file, StoragePath path) {
        try {
            String extension = FileAnalyzer.getExtension(file);
            String contentType = FileAnalyzer.getMimeType(file);
            String filename = UuidGenerator.generateV7() + extension;
            String key = String.join("/", path.buildPath(), filename);
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(getBucket())
                    .key(key)
                    .contentType(contentType)
                    .build();
            s3Client.putObject(request, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
            eventPublisher.publishEvent(StorageCreatedEvent.builder()
                    .path(key)
                    .build());
            return key;
        } catch (IOException | MimeTypeException ex) {
            throw new StorageOperationException(
                    StorageErrorDescriptor.SAVE_FAILED);
        }
    }

    /**
     * Removes a file saved by a transaction that was rolled back. It is not called when the outcome is unknown.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    @Async(value = "fileAsyncExecutor")
    @Retryable(
            includes = InternalStorageException.class,
            maxRetries = 4,
            delayString = "${app.retry.storage.delay:60s}",
            multiplier = 2)
    public void deleteRolledBackFile(StorageCreatedEvent event) {
        delete(StorageDeletedEvent.builder()
                .path(event.path())
                .build());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async(value = "fileAsyncExecutor")
    @Retryable(
            includes = InternalStorageException.class,
            maxRetries = 4,
            delayString = "${app.retry.storage.delay:60s}",
            multiplier = 2)
    @Override
    public void delete(StorageDeletedEvent event) {
        List<ObjectIdentifier> keys = event.paths().stream()
                .map(path ->
                    ObjectIdentifier.builder()
                            .key(path)
                            .build())
                .toList();
        DeleteObjectsResponse response = deleteObjects(keys);
        if (response.hasErrors()) {
            List<String> undeletedFiles = response.errors().stream()
                    .map(S3Error::key)
                    .toList();
            undeletedFiles.forEach(filename -> {
                log.error("Failed to delete file '{}'.", filename);
            });
            throw new InternalStorageException(
                    "Failed to delete file(s): {%s}".formatted(
                            String.join(", ", undeletedFiles)));
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async(value = "fileAsyncExecutor")
    @Retryable(
            includes = InternalStorageException.class,
            maxRetries = 4,
            delayString = "${app.retry.storage.delay:60s}",
            multiplier = 2)
    @Override
    public void deleteDirectory(StorageDirectoryDeletedEvent event) {
        String basePath = event.path().buildPath();
        String prefix = basePath.endsWith("/") ? basePath : basePath + "/";
        ListObjectsV2Request request = ListObjectsV2Request.builder()
                .bucket(getBucket())
                .prefix(prefix)
                .build();
        try {
            s3Client.listObjectsV2Paginator(request).forEach(page -> {
                List<S3Object> objects = page.contents();
                if (!objects.isEmpty()) {
                    List<ObjectIdentifier> keys = objects.stream()
                            .map(object -> ObjectIdentifier.builder()
                                    .key(object.key())
                                    .build())
                            .toList();
                    DeleteObjectsResponse response = deleteObjects(keys);
                    if (response.hasErrors()) {
                        log.error("Failed to delete directory '{}'.", prefix);
                        throw new InternalStorageException(
                                "Failed to delete directory '%s'.".formatted(prefix));
                    }
                }
            });
        } catch (SdkException ex) {
            throw toRetryable(ex);
        }
    }

    @Override
    public FileAccessResponse access(FileAccessRequest request, FileDisposition disposition) {
        try {
            HeadObjectRequest headRequest = HeadObjectRequest.builder()
                    .bucket(getBucket())
                    .key(request.path())
                    .build();
            HeadObjectResponse headResponse = s3Client.headObject(headRequest);
            String filename = request.path().substring(request.path().lastIndexOf("/") + 1);
            GetObjectRequest getRequest = GetObjectRequest.builder()
                    .bucket(getBucket())
                    .responseContentDisposition(ContentDisposition.builder(disposition.value())
                            .filename(filename)
                            .build()
                            .toString())
                    .key(request.path())
                    .build();
            GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                    .signatureDuration(props.presign().timeToLive())
                    .getObjectRequest(getRequest)
                    .build();
            PresignedGetObjectRequest presignedRequest = presigner.presignGetObject(presignRequest);
            return FileAccessResponse.builder()
                    .url(presignedRequest.url().toString())
                    .type(FileProperties.StorageProperties.StorageType.S3)
                    .contentType(MediaType.parseMediaType(headResponse.contentType()).toString())
                    .filename(filename)
                    .contentLength(headResponse.contentLength())
                    .build();
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                throw new StorageOperationException(StorageErrorDescriptor.NOT_FOUND);
            }
            log.error("Failed to access object '{}'.", request.path(), ex);
            throw new InternalStorageException("Failed to access object '%s'.".formatted(request.path()));
        }
    }

    private DeleteObjectsResponse deleteObjects(List<ObjectIdentifier> keys) {
        Delete delete = Delete.builder()
                .objects(keys)
                .quiet(true)
                .build();
        DeleteObjectsRequest request = DeleteObjectsRequest.builder()
                .bucket(getBucket())
                .delete(delete)
                .build();
        try {
            return s3Client.deleteObjects(request);
        } catch (SdkException ex) {
            throw toRetryable(ex);
        }
    }

    /**
     * Only throttling, server errors and communication failures are worth retrying, after the attempts the SDK
     * already makes. Anything else is returned as it is, so it fails at once.
     */
    private RuntimeException toRetryable(SdkException ex) {
        boolean temporary = ex instanceof AwsServiceException serviceException
                ? serviceException.isThrottlingException() || serviceException.statusCode() >= 500
                : ex.getCause() instanceof IOException || ex.retryable();
        return temporary ? new InternalStorageException(ex.getMessage(), ex) : ex;
    }

    private String getBucket() {
        return props.bucketName();
    }

}
