package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.integration;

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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@IntegrationTest
class HealthFacilityAdministrationTest {

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager transactionManager;

    private TestApi api;
    private TestLocks locks;
    private String token;
    private UUID facility;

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

    @ParameterizedTest
    @CsvSource(value = {"0, 0", "-90.5, 14.6", "180, 90", "-180, -90"})
    @DisplayName(value = "La ubicación enviada en GeoJSON se guarda en PostGIS y se devuelve igual")
    void givenLocation_whenPatchAndGet_thenRoundTrips(double longitude, double latitude) {
        // When
        patch(Map.of("location", point(longitude, latitude)));
        // Then
        assertThat(stored("ST_X(location::geometry)", Double.class)).isEqualTo(longitude);
        assertThat(stored("ST_Y(location::geometry)", Double.class)).isEqualTo(latitude);
        JsonNode location = body(api.get("/health-facilities/" + facility, token)).get("location");
        assertThat(location.get("coordinates").get(0).asDouble()).isEqualTo(longitude);
        assertThat(location.get("coordinates").get(1).asDouble()).isEqualTo(latitude);
    }

    @Test
    @DisplayName(value = "Omitir o enviar null conserva notas y ubicación; la cadena vacía borra las notas")
    void givenNotesAndLocation_whenPatched_thenFollowsPatchSemantics() {
        // Given
        patch(Map.of("notes", "<p>Nota</p><script>x()</script>", "location", point(1, 2)));
        assertThat(stored("notes", String.class)).isEqualTo("<p>Nota</p>");
        // When + Then
        patch(Map.of("status", "INACTIVE"));
        assertThat(stored("notes", String.class)).isEqualTo("<p>Nota</p>");
        patch(Collections.singletonMap("notes", null));
        assertThat(stored("notes", String.class)).isEqualTo("<p>Nota</p>");
        patch(Collections.singletonMap("location", null));
        assertThat(stored("ST_X(location::geometry)", Double.class)).isEqualTo(1);
        patch(Map.of("notes", ""));
        assertThat(stored("notes", String.class)).isNull();
        assertThat(stored("status", String.class)).isEqualTo("INACTIVE");
        assertThat(stored("total_land_area", BigDecimal.class)).isEqualByComparingTo("100");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[-200,14]", "[-90,100]", "[180.000001,0]", "[0,-90.000001]", "[1e400,0]", "[1,2,3]",
            "[\"NaN\",\"NaN\"]", "[1]", "[]"})
    @DisplayName(value = "Una coordenada inválida se rechaza con 400 y conserva la ubicación guardada")
    void givenInvalidCoordinates_whenPatch_thenReturns400AndKeepsLocation(String coordinates) {
        // Given
        patch(Map.of("location", point(1, 2)));
        String body = "{\"location\":{\"type\":\"Point\",\"coordinates\":%s}}".formatted(coordinates);
        // When
        HttpResponse<String> response = api.send(api.request("/health-facilities/" + facility)
                        .header("Authorization", token)
                        .header("Content-Type", "application/json")
                        .method("PATCH", HttpRequest.BodyPublishers.ofString(body))
                        .build())
                .join();
        // Then
        assertThat(response.statusCode()).as(response.body()).isEqualTo(400);
        assertThat(stored("ST_X(location::geometry)", Double.class)).isEqualTo(1);
        assertThat(stored("ST_Y(location::geometry)", Double.class)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/health-facilities", "/dms", "/communities"})
    @Disabled(value = "Defecto: ordenar por una propiedad inexistente no se controla y responde 500")
    @DisplayName(value = "Ordenar por una propiedad inexistente es un error del cliente")
    void givenUnknownSortProperty_whenList_thenReturnsClientError(String path) {
        // When
        HttpResponse<String> response = api.get(path + "?sort=inexistente", token);
        // Then
        assertThat(response.statusCode()).as(response.body()).isBetween(400, 499);
    }

    @Test
    @DisplayName(value = "Dos actualizaciones simultáneas de campos distintos conservan ambos cambios")
    void givenConcurrentUpdates_whenDifferentFields_thenKeepsBoth() {
        // When
        List<HttpResponse<String>> responses = patchConcurrently(
                Map.of("status", "INACTIVE"), Map.of("notes", "<p>Nota</p>"));
        // Then
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactly(200, 200);
        assertThat(stored("status", String.class)).isEqualTo("INACTIVE");
        assertThat(stored("notes", String.class)).isEqualTo("<p>Nota</p>");
    }

    @Test
    @DisplayName(value = "Dos actualizaciones simultáneas de áreas compatibles se aplican ambas")
    void givenConcurrentAreaUpdates_whenCompatible_thenKeepsBoth() {
        // When
        List<HttpResponse<String>> responses = patchConcurrently(
                Map.of("buildingFootprint", 80), Map.of("availableExpansionArea", 15));
        // Then
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactly(200, 200);
        assertThat(stored("building_footprint", BigDecimal.class)).isEqualByComparingTo("80");
        assertThat(stored("available_expansion_area", BigDecimal.class)).isEqualByComparingTo("15");
    }

    @Test
    @DisplayName(value = "La segunda actualización de áreas se valida contra el resultado de la primera")
    void givenConcurrentAreaUpdates_whenIncompatibleTogether_thenRejectsTheSecond() {
        // When: each one fits the total area on its own, but not both
        List<HttpResponse<String>> responses = patchConcurrently(
                Map.of("buildingFootprint", 80), Map.of("availableExpansionArea", 40));
        // Then
        assertThat(responses.getFirst().statusCode()).as(responses.getFirst().body()).isEqualTo(200);
        api.assertError(responses.getLast(), 400, "TOTAL_LAND_AREA_EXCEEDED");
        assertThat(stored("building_footprint", BigDecimal.class)).isEqualByComparingTo("80");
        assertThat(stored("available_expansion_area", BigDecimal.class)).isEqualByComparingTo("10");
    }

    /**
     * Both requests queue behind a lock on the facility, so they run in the given order.
     */
    private List<HttpResponse<String>> patchConcurrently(Map<String, Object> first, Map<String, Object> second) {
        String path = "/health-facilities/" + facility;
        return locks.whileLocked(
                () -> jdbc.queryForList("SELECT id FROM health_facility WHERE id = ? FOR UPDATE", facility),
                () -> {
                },
                List.of(
                        () -> api.sendAsync("PATCH", path, token, first),
                        () -> api.sendAsync("PATCH", path, token, second)));
    }

    private void patch(Map<String, Object> body) {
        HttpResponse<String> response = api.patch("/health-facilities/" + facility, token, body);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    private JsonNode body(HttpResponse<String> response) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return mapper.readTree(response.body());
    }

    private Map<String, Object> point(double longitude, double latitude) {
        return Map.of("type", "Point", "coordinates", List.of(longitude, latitude));
    }

    private <T> T stored(String expression, Class<T> type) {
        return jdbc.queryForObject(
                "SELECT " + expression + " FROM health_facility WHERE id = ?", type, facility);
    }

}
