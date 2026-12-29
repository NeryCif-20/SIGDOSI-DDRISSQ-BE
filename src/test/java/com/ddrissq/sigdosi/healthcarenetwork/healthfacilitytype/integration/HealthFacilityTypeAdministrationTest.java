package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.integration;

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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
class HealthFacilityTypeAdministrationTest {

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
    @DisplayName(value = "No admite repetir un código al crear ni al actualizar, sin importar mayúsculas")
    void givenExistingCode_whenRepeated_thenReturns409() {
        // Given
        String code = code();
        create(code);
        UUID other = create(code());
        // When + Then
        api.assertError(api.post("/health-facility-types", token, body(" " + code.toLowerCase() + " ")),
                409, "ALREADY_EXISTS");
        api.assertError(api.patch("/health-facility-types/" + other, token, Map.of("code", code.toLowerCase())),
                409, "ALREADY_EXISTS");
    }

    @Test
    @Disabled(value = "Defecto: la violación de unicidad concurrente no se traduce a 409 y responde 500")
    @DisplayName(value = "De dos altas simultáneas con el mismo código una se crea y la otra recibe 409")
    void givenConcurrentCreations_whenSameCode_thenOneReturns409() {
        // Given
        String code = code();
        Supplier<CompletableFuture<HttpResponse<String>>> request =
                () -> api.sendAsync("POST", "/health-facility-types", token, body(code));
        // When
        List<HttpResponse<String>> responses = locks.whileLocked(
                () -> jdbc.execute("LOCK TABLE health_facility_type IN SHARE MODE"),
                () -> {
                },
                List.of(request, request));
        // Then
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM health_facility_type WHERE code = ?", Integer.class, code)).isOne();
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
    }

    @ParameterizedTest
    @ValueSource(strings = {"code", "name"})
    @Disabled(value = "Defecto: el PATCH admite un código o nombre de solo espacios y lo guarda")
    @DisplayName(value = "Rechaza con 400 un código o nombre en blanco al actualizar, como al crear")
    void givenBlankValue_whenUpdate_thenReturns400(String field) {
        // Given
        UUID type = create(code());
        // When
        HttpResponse<String> response = api.patch("/health-facility-types/" + type, token, Map.of(field, "   "));
        // Then
        api.assertError(response, 400, "REQUEST_VALIDATION_FAILED");
    }

    private UUID create(String code) {
        HttpResponse<String> response = api.post("/health-facility-types", token, body(code));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return UUID.fromString(mapper.readTree(response.body()).get("id").asString());
    }

    private Map<String, Object> body(String code) {
        return Map.of("code", code, "name", "Tipo de prueba");
    }

    private String code() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

}
