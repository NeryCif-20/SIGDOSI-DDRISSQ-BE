package com.ddrissq.sigdosi.common.handler;

import com.ddrissq.sigdosi.shared.support.TestAccounts;
import org.springframework.jdbc.core.JdbcTemplate;
import com.ddrissq.sigdosi.TestcontainersConfiguration;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(value = {TestcontainersConfiguration.class, ErrorResponseIntegrationTest.ProbeController.class})
class ErrorResponseIntegrationTest {

    private static final String SECRET = "detalle-interno-secreto";

    private final JwtEncoder jwtEncoder;
    private final ObjectMapper mapper;
    private final Environment environment;
    private final JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();

    @RestController
    @RequestMapping(path = "/v1/probe")
    static class ProbeController {

        @GetMapping(path = "/failure")
        void failure() {
            throw new IllegalStateException(SECRET);
        }

        @PreAuthorize("hasAuthority('permiso-inexistente')")
        @GetMapping(path = "/forbidden")
        void forbidden() {
        }

    }

    @Test
    @DisplayName(value = "Una excepción no controlada responde 500 sin detalles internos")
    void unhandledExceptionsAreServerErrors() throws Exception {
        HttpResponse<String> response = send("GET", "/v1/probe/failure", bearer(600));

        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(mapper.readTree(response.body()).get("status").asInt()).isEqualTo(500);
        assertThat(response.body()).doesNotContain(SECRET, "trace", "IllegalStateException", "com.ddrissq");
    }

    @Test
    @DisplayName(value = "Los errores de autenticación siguen respondiendo 401")
    void authenticationErrorsStayUnauthorized() throws Exception {
        assertError(send("GET", "/v1/probe/failure", null), 401, "AUTHENTICATION_REQUIRED");
        assertError(send("GET", "/v1/probe/failure", "Bearer no-es-un-jwt"), 401, "TOKEN_INVALID");
        assertError(send("GET", "/v1/probe/failure", bearer(-1800)), 401, "TOKEN_EXPIRED");
        assertError(send("GET", "/error", null), 401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    @DisplayName(value = "La falta de permisos sigue respondiendo 403")
    void missingPermissionsStayForbidden() throws Exception {
        assertError(send("GET", "/v1/probe/forbidden", bearer(600)), 403, "ACCESS_DENIED");
    }

    @Test
    @DisplayName(value = "Los demás estados conservan su comportamiento")
    void otherStatusesAreUnchanged() throws Exception {
        assertThat(send("GET", "/v1/no-existe", bearer(600)).statusCode()).isEqualTo(404);
        assertThat(send("DELETE", "/v1/probe/failure", bearer(600)).statusCode()).isEqualTo(405);
    }

    private String bearer(long secondsToLive) {
        Instant expiresAt = Instant.now().plusSeconds(secondsToLive);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(TestAccounts.admin(jdbc).toString())
                .issuedAt(expiresAt.minusSeconds(3600))
                .expiresAt(expiresAt)
                .claim("authorities", List.of())
                .build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }

    private HttpResponse<String> send(String method, String path, String authorization)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(
                        "http://localhost:" + environment.getProperty("local.server.port") + "/api" + path))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (authorization != null) {
            builder.header("Authorization", authorization);
        }
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private void assertError(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(mapper.readTree(response.body()).get("code").asString()).isEqualTo(code);
    }

}
