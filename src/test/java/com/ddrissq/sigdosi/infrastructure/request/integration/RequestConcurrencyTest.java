package com.ddrissq.sigdosi.infrastructure.request.integration;

import com.ddrissq.sigdosi.infrastructure.request.support.RequestTestRecords;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import com.ddrissq.sigdosi.shared.support.TestAccounts;
import com.ddrissq.sigdosi.shared.support.TestApi;
import com.ddrissq.sigdosi.shared.support.TestLocks;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
class RequestConcurrencyTest {

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager transactionManager;

    private TestApi api;
    private TestLocks locks;

    @BeforeEach
    void setUp() {
        api = new TestApi(environment, mapper, jwtEncoder);
        locks = new TestLocks(transactionManager, jdbc);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        api.close();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName(value = "Editar datos y cambiar el estado de una solicitud a la vez conserva ambos cambios")
    void givenConcurrentChanges_whenDataAndStatus_thenBothArePersisted(boolean statusFirst) {
        // Given
        UUID request = RequestTestRecords.request(jdbc);
        Supplier<CompletableFuture<Integer>> notes = patch(
                request, api.bearer(userWith("REQUESTS_UPDATE")), Map.of("notes", "editado"));
        Supplier<CompletableFuture<Integer>> status = patch(
                request, api.bearer(userWith("REQUEST_STATUS_UPDATE")), Map.of("status", "IN_PROGRESS"));
        // When
        List<Integer> statuses = whileRequestLocked(request, () -> {
        }, statusFirst ? List.of(status, notes) : List.of(notes, status));
        // Then
        assertThat(statuses).containsExactly(200, 200);
        assertThat(column("status", request)).isEqualTo("IN_PROGRESS");
        assertThat(column("notes", request)).isEqualTo("editado");
    }

    @Test
    @DisplayName(value = "Los permisos de una solicitud se comprueban contra su estado vigente")
    void givenStatusChangedWhileWaiting_whenUpdate_thenUsesTheCurrentState() {
        // Given
        UUID request = RequestTestRecords.request(jdbc);
        Supplier<CompletableFuture<Integer>> update = patch(request, api.bearer(userWith("REQUESTS_UPDATE")),
                Map.of("status", "TO_DO", "notes", "editado"));
        // When
        List<Integer> statuses = whileRequestLocked(request,
                () -> jdbc.update("UPDATE request SET status = 'DONE' WHERE id = ?", request),
                List.of(update));
        // Then
        assertThat(statuses).containsExactly(403);
        assertThat(column("status", request)).isEqualTo("DONE");
        assertThat(column("notes", request)).isNull();
    }

    private Supplier<CompletableFuture<Integer>> patch(UUID request, String token, Map<String, Object> body) {
        return () -> api.sendAsync("PATCH", "/requests/" + request, token, body)
                .thenApply(HttpResponse::statusCode);
    }

    private List<Integer> whileRequestLocked(
            UUID request,
            Runnable change,
            List<Supplier<CompletableFuture<Integer>>> requests) {
        return locks.whileLocked(
                () -> jdbc.queryForList("SELECT cast(id AS text) FROM request WHERE id = ? FOR UPDATE", request),
                change,
                requests);
    }

    private UUID userWith(String... authorities) {
        return TestAccounts.user(jdbc, TestAccounts.role(jdbc, List.of(authorities)));
    }

    private String column(String column, UUID request) {
        return jdbc.queryForObject("SELECT " + column + " FROM request WHERE id = ?", String.class, request);
    }

}
