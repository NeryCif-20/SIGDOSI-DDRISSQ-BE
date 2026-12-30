package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.integration;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.repository.HealthFacilityImageRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.ImageContentTestData;
import com.ddrissq.sigdosi.infrastructure.request.support.RequestTestRecords;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import com.ddrissq.sigdosi.shared.support.TestAccounts;
import com.ddrissq.sigdosi.shared.support.TestApi;
import com.ddrissq.sigdosi.shared.support.TestLocks;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@RequiredArgsConstructor
@IntegrationTest
class HealthFacilityImageStorageTest {

    private static final int LIMIT = 3;

    @TempDir
    private static Path storage;

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager transactionManager;
    private final Executor fileAsyncExecutor;

    @MockitoSpyBean
    private HealthFacilityImageRepository repository;

    private TestApi api;
    private TestLocks locks;
    private String token;
    private UUID facility;

    @DynamicPropertySource
    static void isolatedStorage(DynamicPropertyRegistry registry) {
        registry.add("app.files.storage.type", () -> "local");
        registry.add("app.files.storage.local.path", () -> storage.resolve("files").toString());
        registry.add("health-facilities.images.limit", () -> LIMIT);
    }

    @BeforeEach
    void setUp() {
        api = new TestApi(environment, mapper, jwtEncoder);
        locks = new TestLocks(transactionManager, jdbc);
        token = api.bearer(TestAccounts.admin(jdbc));
        facility = RequestTestRecords.healthFacility(jdbc);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        api.close();
    }

    @Test
    @DisplayName(value = "Subir, listar y eliminar mantiene de acuerdo la base de datos y los archivos")
    void givenUploadedImages_whenDelete_thenRemovesRowAndFile() throws IOException {
        // Given
        String kept = path(upload(facility, ImageContentTestData.jpeg()));
        HttpResponse<String> uploaded = upload(facility, ImageContentTestData.webp());
        String removed = path(uploaded);
        assertThat(removed).startsWith("HEALTH_FACILITIES/" + facility + "/").endsWith(".webp");
        assertThat(file(removed)).exists().hasBinaryContent(ImageContentTestData.webp());
        assertThat(mapper.readTree(api.get(images(facility), token).body()).size()).isEqualTo(2);
        long completed = fileTasks().getCompletedTaskCount();
        // When
        HttpResponse<String> response = api.delete(images(facility) + "/" + id(uploaded), token);
        // Then
        assertThat(response.statusCode()).isEqualTo(202);
        awaitFileTask(completed);
        assertThat(file(removed)).doesNotExist();
        assertThat(file(kept)).exists();
        assertThat(rows(facility)).isOne();
    }

    @Test
    @DisplayName(value = "Un establecimiento no puede ver ni eliminar las imágenes de otro")
    void givenImageOfAnotherFacility_whenAccessed_thenIsIsolated() {
        // Given
        HttpResponse<String> uploaded = upload(facility, ImageContentTestData.png());
        UUID other = RequestTestRecords.healthFacility(jdbc);
        // When
        HttpResponse<String> response = api.delete(images(other) + "/" + id(uploaded), token);
        // Then
        api.assertError(response, 404, "NOT_FOUND");
        assertThat(mapper.readTree(api.get(images(other), token).body()).size()).isZero();
        assertThat(file(path(uploaded))).exists();
        assertThat(rows(facility)).isOne();
        api.assertError(api.get(images(UUID.randomUUID()), token), 404, "NOT_FOUND");
        api.assertError(upload(UUID.randomUUID(), ImageContentTestData.png()), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName(value = "Admite imágenes hasta el límite, rechaza la siguiente y libera el cupo al eliminar")
    void givenLimit_whenReached_thenRejectsUntilOneIsDeleted() throws IOException {
        // Given
        HttpResponse<String> first = upload(facility, ImageContentTestData.png());
        for (int count = 1; count < LIMIT; count++) {
            assertThat(upload(facility, ImageContentTestData.png()).statusCode()).isEqualTo(201);
        }
        // When + Then
        api.assertError(upload(facility, ImageContentTestData.png()), 400, "LIMIT_EXCEEDED");
        assertThat(rows(facility)).isEqualTo(LIMIT);
        assertThat(files(facility)).isEqualTo(LIMIT);
        assertThat(api.delete(images(facility) + "/" + id(first), token).statusCode()).isEqualTo(202);
        assertThat(upload(facility, ImageContentTestData.png()).statusCode()).isEqualTo(201);
    }

    @Test
    @DisplayName(value = "Dos subidas simultáneas al último cupo no superan el límite")
    void givenOneSlotLeft_whenUploadedConcurrently_thenOnlyOneIsAccepted() throws IOException {
        // Given
        for (int count = 1; count < LIMIT; count++) {
            upload(facility, ImageContentTestData.png());
        }
        Supplier<CompletableFuture<HttpResponse<String>>> request =
                () -> api.send(uploadRequest(facility, ImageContentTestData.png()));
        // When
        List<HttpResponse<String>> responses = locks.whileLocked(
                () -> jdbc.queryForList("SELECT id FROM health_facility WHERE id = ? FOR UPDATE", facility),
                () -> {
                },
                List.of(request, request));
        // Then
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 400);
        assertThat(rows(facility)).isEqualTo(LIMIT);
        assertThat(files(facility)).isEqualTo(LIMIT);
    }

    @Test
    @DisplayName(value = "El servidor admite el tamaño máximo exacto y rechaza un byte más sin guardar nada")
    void givenSizeAroundTheLimit_whenUploaded_thenOnlyTheExactSizeIsStored() throws IOException {
        // Given
        int maximum = 5 * 1024 * 1024;
        // When
        HttpResponse<String> exact = upload(facility, ImageContentTestData.pngOfSize(maximum));
        HttpResponse<String> over = upload(facility, ImageContentTestData.pngOfSize(maximum + 1));
        // Then
        assertThat(exact.statusCode()).as(exact.body()).isEqualTo(201);
        assertThat(over.statusCode()).as(over.body()).isEqualTo(413);
        assertThat(rows(facility)).isOne();
        assertThat(files(facility)).isOne();
    }

    @Test
    @DisplayName(value = "Cuando el almacenamiento no puede escribir no se registra la imagen")
    void givenUnwritableDirectory_whenUpload_thenReturns500AndSavesNothing() throws IOException {
        // Given
        Path blocked = storage.resolve("files").resolve("HEALTH_FACILITIES").resolve(facility.toString());
        Files.createDirectories(blocked.getParent());
        Files.writeString(blocked, "un archivo donde debería ir la carpeta");
        // When
        HttpResponse<String> response = upload(facility, ImageContentTestData.png());
        // Then
        api.assertError(response, 500, "SAVE_FAILED");
        assertThat(rows(facility)).isZero();
    }

    @Test
    @Disabled(value = "Defecto: el archivo se guarda antes del registro y queda huérfano si el registro falla")
    @DisplayName(value = "Cuando falla el registro no queda ningún archivo guardado")
    void givenPersistenceFailure_whenUpload_thenLeavesNoFile() throws IOException {
        // Given
        doThrow(new IllegalStateException("Fallo provocado por la prueba")).when(repository).save(any());
        // When
        HttpResponse<String> response = upload(facility, ImageContentTestData.png());
        // Then
        assertThat(response.statusCode()).as(response.body()).isEqualTo(500);
        assertThat(rows(facility)).isZero();
        assertThat(files(facility)).isZero();
    }

    @Test
    @DisplayName(value = "De dos borrados simultáneos de una imagen uno recibe 202 y el otro 404")
    void givenConcurrentDeletions_whenSameImage_thenOneReturns404() {
        // Given
        HttpResponse<String> uploaded = upload(facility, ImageContentTestData.png());
        UUID image = id(uploaded);
        Supplier<CompletableFuture<HttpResponse<String>>> request =
                () -> api.sendAsync("DELETE", images(facility) + "/" + image, token, null);
        // When
        List<HttpResponse<String>> responses = locks.whileLocked(
                () -> jdbc.queryForList("SELECT id FROM health_facility_image WHERE id = ? FOR UPDATE", image),
                () -> {
                },
                List.of(request, request));
        // Then
        assertThat(rows(facility)).isZero();
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(202, 404);
    }

    @Test
    @DisplayName(value = "Borrar una imagen no espera a la actualización ni a la subida pendientes del establecimiento")
    void givenPendingUpdateAndUpload_whenDeleteImage_thenNoneBlocksEachOther() {
        // Given
        UUID image = id(upload(facility, ImageContentTestData.png()));
        List<Integer> deletion = new ArrayList<>();
        // When
        List<HttpResponse<String>> responses = locks.whileLocked(
                () -> jdbc.queryForList("SELECT id FROM health_facility WHERE id = ? FOR UPDATE", facility),
                () -> deletion.add(api.delete(images(facility) + "/" + image, token).statusCode()),
                List.of(
                        () -> api.sendAsync("PATCH", "/health-facilities/" + facility, token,
                                Map.of("status", "INACTIVE")),
                        () -> api.send(uploadRequest(facility, ImageContentTestData.png()))));
        // Then
        assertThat(deletion).containsExactly(202);
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactly(200, 201);
        assertThat(rows(facility)).isOne();
    }

    private String images(UUID healthFacility) {
        return "/health-facilities/" + healthFacility + "/images";
    }

    private HttpResponse<String> upload(UUID healthFacility, byte[] content) {
        return api.send(uploadRequest(healthFacility, content)).join();
    }

    private HttpRequest uploadRequest(UUID healthFacility, byte[] content) {
        String boundary = "limite-" + UUID.randomUUID();
        String head = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"image\"; filename=\"imagen\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n";
        String tail = "\r\n--" + boundary + "--\r\n";
        return api.request(images(healthFacility))
                .header("Authorization", token)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArrays(List.of(
                        head.getBytes(StandardCharsets.US_ASCII),
                        content,
                        tail.getBytes(StandardCharsets.US_ASCII))))
                .build();
    }

    private UUID id(HttpResponse<String> uploaded) {
        assertThat(uploaded.statusCode()).as(uploaded.body()).isEqualTo(201);
        return UUID.fromString(mapper.readTree(uploaded.body()).get("id").asString());
    }

    private String path(HttpResponse<String> uploaded) {
        assertThat(uploaded.statusCode()).as(uploaded.body()).isEqualTo(201);
        return mapper.readTree(uploaded.body()).get("path").asString();
    }

    private Path file(String path) {
        return storage.resolve("files").resolve(path);
    }

    private long files(UUID healthFacility) throws IOException {
        Path directory = file("HEALTH_FACILITIES/" + healthFacility);
        if (!Files.isDirectory(directory)) {
            return 0;
        }
        try (Stream<Path> content = Files.list(directory)) {
            return content.count();
        }
    }

    private Integer rows(UUID healthFacility) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM health_facility_image WHERE health_facility_id = ?",
                Integer.class, healthFacility);
    }

    private ThreadPoolExecutor fileTasks() {
        return ((ThreadPoolTaskExecutor) fileAsyncExecutor).getThreadPoolExecutor();
    }

    /**
     * The file is removed by an asynchronous task that is queued before the response; wait until it has finished.
     */
    private void awaitFileTask(long completedBefore) {
        Instant limit = Instant.now().plus(Duration.ofSeconds(20));
        while (fileTasks().getCompletedTaskCount() <= completedBefore) {
            assertThat(Instant.now()).as("El borrado del archivo no terminó").isBefore(limit);
            Thread.onSpinWait();
        }
    }

}
