package com.ddrissq.sigdosi.common.file.storage.integration;

import com.ddrissq.sigdosi.common.file.storage.model.StorageDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StoragePath;
import com.ddrissq.sigdosi.common.file.storage.model.StorageResource;
import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.ImageContentTestData;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RequiredArgsConstructor
@IntegrationTest
class StorageRollbackTest {

    @TempDir
    private static Path storage;

    private final StorageService storageService;
    private final PlatformTransactionManager transactionManager;
    private final ApplicationEventPublisher eventPublisher;
    private final DmsRepository dmsRepository;
    private final JdbcTemplate jdbc;
    private final Executor fileAsyncExecutor;

    private TransactionTemplate transaction;
    private StoragePath directory;

    @DynamicPropertySource
    static void isolatedStorage(DynamicPropertyRegistry registry) {
        registry.add("app.files.storage.type", () -> "local");
        registry.add("app.files.storage.local.path", () -> storage.resolve("files").toString());
        registry.add("app.retry.storage.delay", () -> "10ms");
    }

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
        directory = StoragePath.forResource(StorageResource.HEALTH_FACILITIES, UUID.randomUUID());
    }

    @Test
    @DisplayName(value = "Al confirmar se conserva el archivo nuevo sin encolar ningún borrado")
    void givenTransaction_whenCommit_thenKeepsTheFile() {
        // Given
        long queued = fileTasks().getTaskCount();
        // When
        String path = transaction.execute(status -> save());
        // Then
        assertThat(fileTasks().getTaskCount()).isEqualTo(queued);
        assertThat(file(path)).exists();
    }

    @Test
    @DisplayName(value = "Sin transacción se conserva el archivo sin encolar ningún borrado")
    void givenNoTransaction_whenSave_thenKeepsTheFile() {
        // Given
        long queued = fileTasks().getTaskCount();
        // When
        String path = save();
        // Then
        assertThat(fileTasks().getTaskCount()).isEqualTo(queued);
        assertThat(file(path)).exists();
    }

    @Test
    @DisplayName(value = "Al revertir se eliminan solo los archivos guardados por esa transacción")
    void givenPreviousFiles_whenRollback_thenDeletesOnlyItsOwn() {
        // Given
        String withoutTransaction = save();
        String committed = transaction.execute(status -> save());
        List<String> rolledBack = new ArrayList<>();
        long completed = fileTasks().getCompletedTaskCount();
        // When
        transaction.executeWithoutResult(status -> {
            rolledBack.add(save());
            rolledBack.add(save());
            status.setRollbackOnly();
        });
        // Then
        awaitFileTasks(completed + 2);
        assertThat(rolledBack).allSatisfy(path -> assertThat(file(path)).doesNotExist());
        assertThat(file(withoutTransaction)).exists();
        assertThat(file(committed)).exists();
    }

    @Test
    @DisplayName(value = "Un reemplazo confirmado conserva el archivo nuevo y elimina el anterior")
    void givenReplacement_whenCommit_thenKeepsOnlyTheNewFile() {
        // Given
        String previous = save();
        long completed = fileTasks().getCompletedTaskCount();
        // When
        String replacement = transaction.execute(status -> replace(previous));
        // Then
        awaitFileTasks(completed + 1);
        assertThat(file(previous)).doesNotExist();
        assertThat(file(replacement)).exists();
    }

    @Test
    @DisplayName(value = "Un reemplazo revertido conserva el archivo anterior y elimina el nuevo")
    void givenReplacement_whenRollback_thenKeepsOnlyThePreviousFile() {
        // Given
        String previous = save();
        List<String> replacement = new ArrayList<>();
        long completed = fileTasks().getCompletedTaskCount();
        // When
        transaction.executeWithoutResult(status -> {
            replacement.add(replace(previous));
            status.setRollbackOnly();
        });
        // Then
        awaitFileTasks(completed + 1);
        assertThat(file(previous)).exists();
        assertThat(file(replacement.getFirst())).doesNotExist();
    }

    @Test
    @DisplayName(value = "Si el flush falla durante el commit se elimina el archivo y la base de datos no cambia")
    void givenFailingFlush_whenCommit_thenDeletesTheFile() {
        // Given
        String name = "Sample " + UUID.randomUUID();
        dmsRepository.save(Dms.builder().name(name).build());
        List<String> saved = new ArrayList<>();
        long completed = fileTasks().getCompletedTaskCount();
        // When + Then
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            saved.add(save());
            dmsRepository.save(Dms.builder().name(name).build());
        })).isInstanceOf(DataIntegrityViolationException.class);
        awaitFileTasks(completed + 1);
        assertThat(file(saved.getFirst())).doesNotExist();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dms WHERE name = ?", Integer.class, name)).isOne();
    }

    @Test
    @DisplayName(value = "Si PostgreSQL rechaza el COMMIT se elimina el archivo y la base de datos no cambia")
    void givenDeferredConstraint_whenCommitIsRejected_thenDeletesTheFile() {
        // Given
        jdbc.execute("CREATE TABLE commit_probe (id int UNIQUE DEFERRABLE INITIALLY DEFERRED)");
        try {
            List<String> saved = new ArrayList<>();
            long completed = fileTasks().getCompletedTaskCount();
            // When + Then
            assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
                saved.add(save());
                jdbc.update("INSERT INTO commit_probe VALUES (1)");
                jdbc.update("INSERT INTO commit_probe VALUES (1)");
            })).isInstanceOf(RuntimeException.class);
            awaitFileTasks(completed + 1);
            assertThat(file(saved.getFirst())).doesNotExist();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM commit_probe", Integer.class)).isZero();
        } finally {
            jdbc.execute("DROP TABLE commit_probe");
        }
    }

    @Test
    @ExtendWith(value = OutputCaptureExtension.class)
    @DisplayName(value = "Un fallo al eliminar se registra sin ocultar el error que provocó la reversión")
    void givenUndeletableFile_whenRollback_thenKeepsTheOriginalError(CapturedOutput output) {
        // Given
        IllegalStateException original = new IllegalStateException("Fallo provocado por la prueba");
        List<String> saved = new ArrayList<>();
        long completed = fileTasks().getCompletedTaskCount();
        // When + Then
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            saved.add(save());
            replaceWithNonEmptyDirectory(file(saved.getFirst()));
            throw original;
        })).isSameAs(original);
        awaitFileTasks(completed + 1);
        assertThat(file(saved.getFirst())).isDirectory();
        assertThat(StringUtils.countOccurrencesOf(
                output.getOut(), "Failed to delete file '" + saved.getFirst() + "'")).isEqualTo(5);
    }

    private String save() {
        return storageService.save(
                new MockMultipartFile("image", ImageContentTestData.png()), directory);
    }

    /**
     * Same steps a service follows to replace a file.
     */
    private String replace(String previous) {
        String replacement = save();
        eventPublisher.publishEvent(StorageDeletedEvent.builder()
                .path(previous)
                .build());
        return replacement;
    }

    private void replaceWithNonEmptyDirectory(Path path) {
        try {
            Files.delete(path);
            Files.createDirectory(path);
            Files.createFile(path.resolve("contenido"));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private Path file(String path) {
        return storage.resolve("files").resolve(path);
    }

    private ThreadPoolExecutor fileTasks() {
        return ((ThreadPoolTaskExecutor) fileAsyncExecutor).getThreadPoolExecutor();
    }

    private void awaitFileTasks(long completedCount) {
        Instant limit = Instant.now().plus(Duration.ofSeconds(20));
        while (fileTasks().getCompletedTaskCount() < completedCount) {
            assertThat(Instant.now()).as("El borrado del archivo no terminó").isBefore(limit);
            Thread.onSpinWait();
        }
    }

}
