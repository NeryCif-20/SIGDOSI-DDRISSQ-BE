package com.ddrissq.sigdosi.common.file.storage.service;

import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.configuration.FileProperties;
import com.ddrissq.sigdosi.common.file.storage.configuration.LocalStorageProperties;
import com.ddrissq.sigdosi.common.file.storage.dto.FileAccessRequest;
import com.ddrissq.sigdosi.common.file.storage.dto.FileAccessResponse;
import com.ddrissq.sigdosi.common.file.storage.error.StorageErrorDescriptor;
import com.ddrissq.sigdosi.common.file.storage.exception.InternalStorageException;
import com.ddrissq.sigdosi.common.file.storage.exception.StorageOperationException;
import com.ddrissq.sigdosi.common.file.storage.model.*;
import com.ddrissq.sigdosi.common.file.storage.repository.FileTokenRepository;
import com.ddrissq.sigdosi.common.file.util.FileAnalyzer;
import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.common.util.UuidGenerator;
import com.ddrissq.sigdosi.iam.security.securetoken.service.SecureTokenService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.mime.MimeTypeException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.FileSystemUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(value = "app.files.storage.type", havingValue = "local")
@Component
public class StorageServiceImpl implements StorageService {

    private final LocalStorageProperties props;
    private final FileTokenRepository repository;
    private final SecureTokenService tokenService;
    private final HashService hashService;
    private final ApplicationEventPublisher eventPublisher;

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(getPath());
        } catch (IOException ex) {
            throw new StorageOperationException(
                    StorageErrorDescriptor.INITIALIZATION_FAILED);
        }
    }

    @Override
    public String save(MultipartFile file, StoragePath path) {
        try {
            String extension = FileAnalyzer.getExtension(file);
            String filename = UuidGenerator.generateV7() + extension;
            Path targetDirectory = getPath().resolve(path.buildPath()).normalize();
            Files.createDirectories(targetDirectory);
            Path targetLocation = targetDirectory
                    .resolve(filename).normalize();
            Files.copy(
                    file.getInputStream(),
                    targetLocation,
                    StandardCopyOption.REPLACE_EXISTING);
            String storedPath = getPath().relativize(targetLocation)
                    .toString()
                    .replace("\\", "/");
            eventPublisher.publishEvent(StorageCreatedEvent.builder()
                    .path(storedPath)
                    .build());
            return storedPath;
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
        List<String> undeletedFiles = new ArrayList<>();
        for (String path : event.paths()) {
            Path file = getPath().resolve(path)
                    .normalize();
            try {
                Files.deleteIfExists(file);
            } catch (IOException ex) {
                log.error("Failed to delete file '{}'.", path, ex);
                undeletedFiles.add(path);
            }
        }
        if (!undeletedFiles.isEmpty()) {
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
        Path directory = getPath().resolve(event.path().buildPath()).normalize();
        if (Files.notExists(directory)) {
            return;
        }
        try {
            FileSystemUtils.deleteRecursively(directory);
        } catch (IOException ex) {
            log.error("Failed to delete directory '{}'.", directory);
            throw new InternalStorageException(
                    "Failed to delete directory '%s'.".formatted(directory.toString()), ex);
        }
    }

    @Transactional
    @Override
    public FileAccessResponse access(FileAccessRequest request, FileDisposition disposition) {
        Resource resource = loadResource(request.path());
        try {
            FileMetadata metadata = getMetadata(resource);
            String token = tokenService.generate(32);
            String tokenHash = hashService.digestHex(token, "SHA-256");
            Instant expiresAt = Instant.now().plus(
                    props.fileToken().timeToLive());
            FileToken fileToken = FileToken.builder()
                    .tokenHash(tokenHash)
                    .path(request.path())
                    .disposition(disposition)
                    .expiresAt(expiresAt)
                    .build();
            repository.save(fileToken);
            return FileAccessResponse.builder()
                    .url(token)
                    .type(FileProperties.StorageProperties.StorageType.LOCAL)
                    .contentType(metadata.contentType().toString())
                    .filename(metadata.filename())
                    .contentLength(metadata.contentLength())
                    .build();
        } catch (IOException | MimeTypeException ex) {
            throw new StorageOperationException(
                    StorageErrorDescriptor.LOAD_FAILED);
        }

    }

    @Transactional
    public FileContentResult content(String token) {
        String tokenHash = hashService.digestHex(token, "SHA-256");
        FileToken fileToken = repository.findValidByTokenHash(tokenHash)
                .orElseThrow(() -> new StorageOperationException(
                        StorageErrorDescriptor.LOAD_FAILED));
        Resource resource = loadResource(fileToken.getPath());
        try {
            FileMetadata metadata = getMetadata(resource);
            return FileContentResult.builder()
                    .resource(resource)
                    .contentType(metadata.contentType())
                    .contentLength(metadata.contentLength())
                    .disposition(fileToken.getDisposition())
                    .disposition(FileDisposition.ATTACHMENT)
                    .build();
        } catch (IOException | MimeTypeException ex) {
            throw new StorageOperationException(
                    StorageErrorDescriptor.LOAD_FAILED);
        }
    }

    @Transactional
    public void deleteAllExpiredTokens() {
        repository.deleteAllExpired();
    }

    private Resource loadResource(String path) {
        Path root = getPath();
        Path file = root.resolve(path).normalize();
        Resource resource = new FileSystemResource(file);
        if (!file.startsWith(root) || !Files.isRegularFile(file) || !isInside(root, file)) {
            throw new ResourceNotFoundException(
                    StorageErrorDescriptor.NOT_FOUND);
        }
        if (!resource.isReadable()) {
            throw new StorageOperationException(
                    StorageErrorDescriptor.LOAD_FAILED);
        }
        return resource;
    }

    private boolean isInside(Path root, Path file) {
        try {
            return file.toRealPath().startsWith(root.toRealPath());
        } catch (IOException ex) {
            return false;
        }
    }

    private FileMetadata getMetadata(Resource resource)
            throws IOException, MimeTypeException {
        MediaType contentType = MediaType.parseMediaType(
                FileAnalyzer.getMimeType(resource));
        return FileMetadata.builder()
                .contentType(contentType)
                .contentLength(resource.contentLength())
                .filename(resource.getFilename())
                .build();
    }

    private Path getPath() {
        return props.path().toAbsolutePath().normalize();
    }

}
