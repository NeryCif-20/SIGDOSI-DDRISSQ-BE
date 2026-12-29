package com.ddrissq.sigdosi.healthcarenetwork.community.integration;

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
class CommunityAdministrationTest {

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager transactionManager;

    private TestApi api;
    private TestLocks locks;
    private String token;
    private UUID riss;

    @BeforeEach
    void setUp() {
        api = new TestApi(environment, mapper, jwtEncoder);
        locks = new TestLocks(transactionManager, jdbc);
        token = api.bearer(TestAccounts.admin(jdbc));
        riss = riss();
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        api.close();
    }

    @Test
    @DisplayName(value = "No admite repetir una comunidad al crear, renombrar ni mover")
    void givenExistingCommunity_whenRepeated_thenReturns409() {
        // Given
        String name = "Comunidad " + word();
        create(riss, name);
        UUID other = create(riss, "Comunidad " + word());
        UUID elsewhere = create(riss(), name);
        // When + Then
        api.assertError(api.post("/communities", token, body(riss, " " + name.toUpperCase())),
                409, "ALREADY_EXISTS");
        api.assertError(api.patch("/communities/" + other, token, Map.of("name", name)), 409, "ALREADY_EXISTS");
        api.assertError(api.patch("/communities/" + elsewhere, token, Map.of("riss", riss)),
                409, "ALREADY_EXISTS");
    }

    @Test
    @Disabled(value = "Defecto: la unicidad se comprueba sin compactar espacios internos y la base responde 500")
    @DisplayName(value = "No admite al crear un nombre que al normalizar espacios internos ya existe")
    void givenNameWithExtraSpaces_whenCreate_thenReturns409() {
        // Given
        String word = word();
        create(riss, "Comunidad " + word);
        // When
        HttpResponse<String> response = api.post("/communities", token, body(riss, "Comunidad   " + word));
        // Then
        api.assertError(response, 409, "ALREADY_EXISTS");
    }

    @Test
    @Disabled(value = "Defecto: la unicidad se comprueba sin compactar espacios internos y la base responde 500")
    @DisplayName(value = "No admite al actualizar un nombre que al normalizar espacios internos ya existe")
    void givenNameWithExtraSpaces_whenUpdate_thenReturns409() {
        // Given
        String word = word();
        create(riss, "Comunidad " + word);
        UUID other = create(riss, "Comunidad " + word());
        // When
        HttpResponse<String> response = api.patch(
                "/communities/" + other, token, Map.of("name", "Comunidad   " + word));
        // Then
        api.assertError(response, 409, "ALREADY_EXISTS");
    }

    @Test
    @Disabled(value = "Defecto: la violación de unicidad concurrente no se traduce a 409 y responde 500")
    @DisplayName(value = "De dos altas simultáneas de la misma comunidad una se crea y la otra recibe 409")
    void givenConcurrentCreations_whenSameCommunity_thenOneReturns409() {
        // Given
        String name = "Comunidad " + word();
        Supplier<CompletableFuture<HttpResponse<String>>> request =
                () -> api.sendAsync("POST", "/communities", token, body(riss, name));
        // When
        List<HttpResponse<String>> responses = locks.whileLocked(
                () -> jdbc.execute("LOCK TABLE community IN SHARE MODE"),
                () -> {
                },
                List.of(request, request));
        // Then
        assertThat(jdbc.queryForObject("SELECT count(*) FROM community WHERE riss_id = ?", Integer.class, riss))
                .isOne();
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
    }

    @Test
    @Disabled(value = "Defecto: el PATCH no valida el territorio; un negativo llega a la base y responde 500")
    @DisplayName(value = "Rechaza con 400 un territorio negativo al actualizar")
    void givenNegativeTerritory_whenUpdate_thenReturns400() {
        // Given
        UUID community = create(riss, "Comunidad " + word());
        // When
        HttpResponse<String> response = api.patch("/communities/" + community, token, Map.of("territory", -1));
        // Then
        api.assertError(response, 400, "REQUEST_VALIDATION_FAILED");
    }

    @Test
    @Disabled(value = "Defecto: el PATCH no exige un territorio positivo como la creación y guarda 0")
    @DisplayName(value = "Rechaza con 400 un territorio cero al actualizar")
    void givenZeroTerritory_whenUpdate_thenReturns400() {
        // Given
        UUID community = create(riss, "Comunidad " + word());
        // When
        HttpResponse<String> response = api.patch("/communities/" + community, token, Map.of("territory", 0));
        // Then
        api.assertError(response, 400, "REQUEST_VALIDATION_FAILED");
    }

    @Test
    @Disabled(value = "Defecto: el PATCH no exige una población positiva como la creación y la guarda")
    @DisplayName(value = "Rechaza con 400 una población negativa al actualizar")
    void givenNegativePopulation_whenUpdate_thenReturns400() {
        // Given
        UUID community = create(riss, "Comunidad " + word());
        // When
        HttpResponse<String> response = api.patch("/communities/" + community, token, Map.of("population", -5));
        // Then
        api.assertError(response, 400, "REQUEST_VALIDATION_FAILED");
    }

    private UUID riss() {
        UUID dms = id(api.post("/dms", token, Map.of("name", "Dms " + word())));
        return id(api.post("/riss", token, Map.of("dms", dms, "name", "Riss " + word())));
    }

    private UUID create(UUID riss, String name) {
        return id(api.post("/communities", token, body(riss, name)));
    }

    private UUID id(HttpResponse<String> response) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return UUID.fromString(mapper.readTree(response.body()).get("id").asString());
    }

    private Map<String, Object> body(UUID riss, String name) {
        return Map.of("riss", riss, "name", name, "territory", 1, "sector", "A", "population", 100);
    }

    private String word() {
        return "x" + UUID.randomUUID().toString().substring(0, 12);
    }

}
