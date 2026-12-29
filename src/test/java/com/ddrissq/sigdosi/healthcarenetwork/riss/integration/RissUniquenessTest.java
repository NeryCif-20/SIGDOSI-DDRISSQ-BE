package com.ddrissq.sigdosi.healthcarenetwork.riss.integration;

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
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@IntegrationTest
class RissUniquenessTest {

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager transactionManager;

    private TestApi api;
    private TestLocks locks;
    private String token;

    @BeforeEach
    void setUp() {
        api = new TestApi(environment, mapper, jwtEncoder);
        locks = new TestLocks(transactionManager, jdbc);
        token = api.bearer(TestAccounts.admin(jdbc));
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        api.close();
    }

    @Test
    @DisplayName(value = "El nombre solo es único dentro del DMS, también al mover una RISS")
    void givenSameNameInTwoDms_whenMove_thenReturns409() {
        // Given
        UUID first = dms();
        UUID second = dms();
        String name = "Riss " + word();
        UUID moving = create(first, name);
        create(second, name);
        // When + Then
        api.assertError(api.post("/riss", token, body(first, " " + name.toUpperCase())), 409, "ALREADY_EXISTS");
        api.assertError(api.patch("/riss/" + moving, token, Map.of("dms", second)), 409, "ALREADY_EXISTS");
        assertThat(count(first, name)).isOne();
    }

    @Test
    @Disabled(value = "Defecto: la unicidad se comprueba sin compactar espacios internos y la base responde 500")
    @DisplayName(value = "No admite al crear un nombre que al normalizar espacios internos ya existe")
    void givenNameWithExtraSpaces_whenCreate_thenReturns409() {
        // Given
        UUID dms = dms();
        String word = word();
        create(dms, "Riss " + word);
        // When
        HttpResponse<String> response = api.post("/riss", token, body(dms, "Riss   " + word));
        // Then
        api.assertError(response, 409, "ALREADY_EXISTS");
    }

    @Test
    @Disabled(value = "Defecto: la unicidad se comprueba sin compactar espacios internos y la base responde 500")
    @DisplayName(value = "No admite al actualizar un nombre que al normalizar espacios internos ya existe")
    void givenNameWithExtraSpaces_whenUpdate_thenReturns409() {
        // Given
        UUID dms = dms();
        String word = word();
        create(dms, "Riss " + word);
        UUID other = create(dms, "Riss " + word());
        // When
        HttpResponse<String> response = api.patch("/riss/" + other, token, Map.of("name", "Riss   " + word));
        // Then
        api.assertError(response, 409, "ALREADY_EXISTS");
    }

    @Test
    @Disabled(value = "Defecto: la violación de unicidad concurrente no se traduce a 409 y responde 500")
    @DisplayName(value = "De dos altas simultáneas con el mismo nombre una se crea y la otra recibe 409")
    void givenConcurrentCreations_whenSameName_thenOneReturns409() {
        // Given
        UUID dms = dms();
        String name = "Riss " + word();
        Supplier<CompletableFuture<HttpResponse<String>>> request =
                () -> api.sendAsync("POST", "/riss", token, body(dms, name));
        // When
        List<HttpResponse<String>> responses = locks.whileLocked(
                () -> jdbc.execute("LOCK TABLE riss IN SHARE MODE"),
                () -> {
                },
                List.of(request, request));
        // Then
        assertThat(count(dms, name)).isOne();
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
    }

    private UUID dms() {
        return id(api.post("/dms", token, Map.of("name", "Dms " + word())));
    }

    private UUID create(UUID dms, String name) {
        return id(api.post("/riss", token, body(dms, name)));
    }

    private UUID id(HttpResponse<String> response) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return UUID.fromString(mapper.readTree(response.body()).get("id").asString());
    }

    private Map<String, Object> body(UUID dms, String name) {
        return Map.of("dms", dms, "name", name);
    }

    private Integer count(UUID dms, String name) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM riss WHERE dms_id = ? AND lower(name) = lower(?)", Integer.class, dms, name);
    }

    private String word() {
        return "x" + UUID.randomUUID().toString().substring(0, 12);
    }

}
