package com.ddrissq.sigdosi.iam.security.integration;

import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import com.ddrissq.sigdosi.shared.support.TestAccounts;
import com.ddrissq.sigdosi.shared.support.TestApi;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.*;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@IntegrationTest
class TokenAuthenticationTest {

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;

    private TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(environment, mapper, jwtEncoder);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        api.close();
    }

    @Test
    @DisplayName(value = "Distingue credenciales ausentes, inválidas y expiradas")
    void givenBearerTokens_whenRequest_thenKeepsEachErrorCode() throws JOSEException {
        // Given
        UUID user = TestAccounts.user(jdbc, TestAccounts.role(jdbc, List.of()));
        JwtEncoder foreignEncoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(
                new JWKSet((RSAKey) new RSAKeyGenerator(2048).generate())));
        Instant now = Instant.now();
        // When + Then
        api.assertError(me(null), 401, "AUTHENTICATION_REQUIRED");
        api.assertError(me("Bearer a b"), 401, "TOKEN_INVALID");
        api.assertError(me("Bearer not-a-jwt"), 401, "TOKEN_INVALID");
        api.assertError(me(token(foreignEncoder, user, now.plusSeconds(600), null)), 401, "TOKEN_INVALID");
        api.assertError(me(token(foreignEncoder, user, now.minusSeconds(1800), null)), 401, "TOKEN_INVALID");
        api.assertError(me(token(jwtEncoder, user, now.plusSeconds(7200), now.plusSeconds(3600))),
                401, "TOKEN_INVALID");
        api.assertError(me(token(jwtEncoder, user, now.minusSeconds(1800), null)), 401, "TOKEN_EXPIRED");
        assertThat(me(token(jwtEncoder, user, now.minusSeconds(10), null)).statusCode()).isEqualTo(200);
        assertThat(me(token(jwtEncoder, user, now.plusSeconds(600), null)).statusCode()).isEqualTo(200);
        assertThat(mapper.readTree(me("Bearer not-a-jwt").body()).get("detail").asString())
                .isEqualTo("El token es inválido");
    }

    @Test
    @DisplayName(value = "Un token ya emitido refleja los permisos, el rol y el estado actuales")
    void givenIssuedToken_whenAccountChanges_thenAppliesCurrentPermissions() {
        // Given
        UUID role = TestAccounts.role(jdbc, List.of("DMS_READ"));
        UUID user = TestAccounts.user(jdbc, role);
        String token = api.bearer(user);
        // When + Then
        assertThat(api.get("/dms", token).statusCode()).isEqualTo(200);
        jdbc.update("DELETE FROM role_permission WHERE role_id = ?", role);
        api.assertError(api.get("/dms", token), 403, "ACCESS_DENIED");
        TestAccounts.grant(jdbc, role, "DMS_READ");
        assertThat(api.get("/dms", token).statusCode()).isEqualTo(200);
        jdbc.update("UPDATE user_account SET role_id = ? WHERE id = ?", TestAccounts.role(jdbc, List.of()), user);
        api.assertError(api.get("/dms", token), 403, "ACCESS_DENIED");
        jdbc.update("UPDATE user_account SET status = 'DISABLED' WHERE id = ?", user);
        api.assertError(api.get("/users/me", token), 401, "AUTHENTICATION_DISABLED");
        api.assertError(api.get("/users/me", api.bearer(UUID.randomUUID())), 401, "TOKEN_INVALID");
        api.assertError(api.get("/dms", null), 401, "AUTHENTICATION_REQUIRED");
    }

    private HttpResponse<String> me(String authorization) {
        return api.get("/users/me", authorization);
    }

    private String token(JwtEncoder encoder, UUID subject, Instant expiresAt, Instant notBefore) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(subject.toString())
                .issuedAt(expiresAt.minusSeconds(3600))
                .expiresAt(expiresAt);
        if (notBefore != null) {
            claims.notBefore(notBefore);
        }
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(claims.build())).getTokenValue();
    }

}
