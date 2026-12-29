package com.ddrissq.sigdosi.shared.support;

import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

public record TestApi(Environment environment, ObjectMapper mapper, JwtEncoder jwtEncoder, HttpClient http)
        implements AutoCloseable {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    public TestApi(Environment environment, ObjectMapper mapper, JwtEncoder jwtEncoder) {
        this(environment, mapper, jwtEncoder, HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
    }

    /**
     * Cancels the requests still in flight instead of waiting for them.
     */
    @Override
    public void close() throws InterruptedException {
        http.shutdownNow();
        assertThat(http.awaitTermination(TIMEOUT)).isTrue();
    }

    public String bearer(UUID user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }

    public HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(
                        "http://localhost:" + environment.getProperty("local.server.port") + "/api/v1" + path))
                .timeout(TIMEOUT);
    }

    public CompletableFuture<HttpResponse<String>> send(HttpRequest request) {
        return http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    public CompletableFuture<HttpResponse<String>> sendAsync(
            String method,
            String path,
            String token,
            Map<String, Object> body) {
        HttpRequest.Builder builder = request(path)
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        if (token != null) {
            builder.header("Authorization", token);
        }
        return send(builder.build());
    }

    public HttpResponse<String> get(String path, String token) {
        return sendAsync("GET", path, token, null).join();
    }

    public HttpResponse<String> post(String path, String token, Map<String, Object> body) {
        return sendAsync("POST", path, token, body).join();
    }

    public HttpResponse<String> patch(String path, String token, Map<String, Object> body) {
        return sendAsync("PATCH", path, token, body).join();
    }

    public HttpResponse<String> delete(String path, String token) {
        return sendAsync("DELETE", path, token, null).join();
    }

    public void assertError(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(mapper.readTree(response.body()).get("code").asString()).isEqualTo(code);
    }

}
