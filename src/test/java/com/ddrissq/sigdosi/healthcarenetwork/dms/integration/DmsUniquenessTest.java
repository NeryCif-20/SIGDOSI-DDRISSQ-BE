package com.ddrissq.sigdosi.healthcarenetwork.dms.integration;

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
import java.util.function.Supplier;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@IntegrationTest
class DmsUniquenessTest {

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
    @DisplayName(value = "No admite nombres que solo difieren en mayúsculas o espacios exteriores")
    void givenEquivalentName_whenCreateOrUpdate_thenReturns409() {
        // Given
        String word = word();
        create("Dms " + word);
        UUID other = create("Dms " + word());
        // When + Then
        api.assertError(api.post("/dms", token, body("  dms " + word.toUpperCase() + " ")), 409, "ALREADY_EXISTS");
        api.assertError(api.patch("/dms/" + other, token, body("DMS " + word + "  ")), 409, "ALREADY_EXISTS");
    }

    @Test
    @Disabled(value = "Defecto: la unicidad se comprueba sin compactar espacios internos y la base responde 500")
    @DisplayName(value = "No admite al crear un nombre que al normalizar espacios internos ya existe")
    void givenNameWithExtraSpaces_whenCreate_thenReturns409() {
        // Given
        String word = word();
        create("Dms " + word);
        // When
        HttpResponse<String> response = api.post("/dms", token, body("Dms   " + word));
        // Then
        api.assertError(response, 409, "ALREADY_EXISTS");
    }

    @Test
    @Disabled(value = "Defecto: la unicidad se comprueba sin compactar espacios internos y la base responde 500")
    @DisplayName(value = "No admite al actualizar un nombre que al normalizar espacios internos ya existe")
    void givenNameWithExtraSpaces_whenUpdate_thenReturns409() {
        // Given
        String word = word();
        create("Dms " + word);
        UUID other = create("Dms " + word());
        // When
        HttpResponse<String> response = api.patch("/dms/" + other, token, body("Dms   " + word));
        // Then
        api.assertError(response, 409, "ALREADY_EXISTS");
    }

    @Test
    @Disabled(value = "Defecto: la violación de unicidad concurrente no se traduce a 409 y responde 500")
    @DisplayName(value = "De dos altas simultáneas con el mismo nombre una se crea y la otra recibe 409")
    void givenConcurrentCreations_whenSameName_thenOneReturns409() {
        // Given
        String name = "Dms " + word();
        Supplier<CompletableFuture<HttpResponse<String>>> request =
                () -> api.sendAsync("POST", "/dms", token, body(name));
        // When
        List<HttpResponse<String>> responses = locks.whileLocked(
                () -> jdbc.execute("LOCK TABLE dms IN SHARE MODE"),
                () -> {
                },
                List.of(request, request));
        // Then
        assertThat(count(name)).isOne();
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
    }

    @Test
    @Disabled(value = "Defecto: la violación de unicidad de un renombrado simultáneo responde 500")
    @DisplayName(value = "De dos renombrados simultáneos al mismo nombre uno se aplica y el otro recibe 409")
    void givenConcurrentRenames_whenSameName_thenOneReturns409() {
        // Given
        UUID first = create("Dms " + word());
        UUID second = create("Dms " + word());
        String name = "Dms " + word();
        // When
        List<HttpResponse<String>> responses = locks.whileLocked(
                () -> jdbc.execute("LOCK TABLE dms IN SHARE MODE"),
                () -> {
                },
                List.of(
                        () -> api.sendAsync("PATCH", "/dms/" + first, token, body(name)),
                        () -> api.sendAsync("PATCH", "/dms/" + second, token, body(name))));
        // Then
        assertThat(count(name)).isOne();
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 409);
    }

    private UUID create(String name) {
        HttpResponse<String> response = api.post("/dms", token, body(name));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return UUID.fromString(mapper.readTree(response.body()).get("id").asString());
    }

    private Map<String, Object> body(String name) {
        return Map.of("name", name);
    }

    private Integer count(String name) {
        return jdbc.queryForObject("SELECT count(*) FROM dms WHERE lower(name) = lower(?)", Integer.class, name);
    }

    private String word() {
        return "x" + UUID.randomUUID().toString().substring(0, 12);
    }

}
