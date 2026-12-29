package com.ddrissq.sigdosi.iam.auth.integration;

import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.auth.mail.service.AuthMailService;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.repository.RefreshTokenRepository;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.service.RefreshTokenService;
import com.ddrissq.sigdosi.iam.auth.support.AuthFlows;
import com.ddrissq.sigdosi.iam.auth.support.AuthFlows.Account;
import com.ddrissq.sigdosi.iam.auth.support.AuthFlows.Response;
import com.ddrissq.sigdosi.iam.security.jwt.service.JwtService;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static com.ddrissq.sigdosi.iam.auth.support.AuthFlows.REFRESH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@RequiredArgsConstructor
@IntegrationTest
class RefreshSessionTest {

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final HashService hashService;
    private final PlatformTransactionManager transactionManager;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenService refreshTokenService;
    private final UserRepository userRepository;

    @MockitoBean
    private AuthMailService mailService;

    @MockitoSpyBean
    private JwtService jwtService;

    private AuthFlows auth;
    private TestLocks locks;

    @BeforeEach
    void setUp() {
        auth = new AuthFlows(new TestApi(environment, mapper, jwtEncoder),
                jdbc, passwordEncoder, hashService, mailService);
        locks = new TestLocks(transactionManager, jdbc);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        auth.api().close();
    }

    @Test
    @DisplayName(value = "Renueva un refresh token válido y rechaza el expirado o ausente")
    void givenRefreshTokens_whenRefresh_thenRotatesOnlyTheValidOne() {
        // Given
        String first = auth.login(auth.account("ACTIVE"));
        // When
        Response renewed = auth.refresh(first);
        // Then
        assertThat(renewed.status()).isEqualTo(200);
        assertThat(renewed.body().get("accessToken").asString()).isNotBlank();
        String second = renewed.cookie(REFRESH);
        assertThat(second).isNotBlank().isNotEqualTo(first);
        assertThat(auth.isRevoked(first)).isTrue();
        assertThat(auth.isRevoked(second)).isFalse();

        auth.expire(second);
        auth.assertError(auth.refresh(second), 401, "CREDENTIALS_INVALID");
        assertThat(auth.isRevoked(second)).isFalse();
        auth.assertError(auth.refresh("desconocido"), 401, "CREDENTIALS_INVALID");
        auth.assertError(auth.refresh(null), 400, "REQUEST_COOKIE_REQUIRED");
    }

    @Test
    @DisplayName(value = "La revocación de la familia persiste aunque la petición falle")
    void givenRotatedToken_whenReused_thenRevokesTheWholeFamily() {
        // Given
        Account account = auth.account("ACTIVE");
        String first = auth.login(account);
        String second = auth.refresh(first).cookie(REFRESH);
        String otherSession = auth.login(account);
        // When
        Response reused = auth.refresh(first);
        // Then
        auth.assertError(reused, 401, "CREDENTIALS_INVALID");
        assertThat(auth.activeTokens(first)).isZero();
        auth.assertError(auth.refresh(second), 401, "CREDENTIALS_INVALID");
        assertThat(auth.refresh(otherSession).status()).isEqualTo(200);
    }

    @Test
    @DisplayName(value = "Dos renovaciones simultáneas del mismo token no rotan dos veces")
    void givenSameToken_whenRefreshedConcurrently_thenRotatesOnce() {
        // Given
        String token = auth.login(auth.account("ACTIVE"));
        // When
        List<Response> responses = whileFamilyLocked(token,
                List.of(() -> auth.refreshAsync(token), () -> auth.refreshAsync(token)));
        // Then
        assertThat(responses).extracting(Response::status).containsExactlyInAnyOrder(200, 401);
        assertThat(auth.tokensInFamily(token)).isEqualTo(2);
        assertThat(auth.activeTokens(token)).isZero();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName(value = "Una reutilización concurrente con la rotación no deja tokens vivos")
    void givenRotatedToken_whenReusedDuringRotation_thenLeavesNoActiveTokens(boolean rotationFirst) {
        // Given
        String old = auth.login(auth.account("ACTIVE"));
        String current = auth.refresh(old).cookie(REFRESH);
        Supplier<CompletableFuture<Response>> rotation = () -> auth.refreshAsync(current);
        Supplier<CompletableFuture<Response>> reuse = () -> auth.refreshAsync(old);
        // When
        List<Response> responses = whileFamilyLocked(old,
                rotationFirst ? List.of(rotation, reuse) : List.of(reuse, rotation));
        // Then
        assertThat(responses).extracting(Response::status)
                .containsExactly(rotationFirst ? new Integer[]{200, 401} : new Integer[]{401, 401});
        assertThat(auth.activeTokens(old)).isZero();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName(value = "Logout concurrente con refresh cierra la sesión en cualquier orden")
    void givenSession_whenLogoutAndRefreshConcurrently_thenSessionIsClosed(boolean refreshFirst) {
        // Given
        String token = auth.login(auth.account("ACTIVE"));
        Supplier<CompletableFuture<Response>> refresh = () -> auth.refreshAsync(token);
        Supplier<CompletableFuture<Response>> logout = () -> auth.logoutAsync(token);
        // When
        List<Response> responses = whileFamilyLocked(token,
                refreshFirst ? List.of(refresh, logout) : List.of(logout, refresh));
        // Then
        assertThat(responses).extracting(Response::status)
                .containsExactly(refreshFirst ? new Integer[]{200, 204} : new Integer[]{204, 401});
        assertThat(auth.activeTokens(token)).isZero();
    }

    @Test
    @DisplayName(value = "El bloqueo de una sesión no detiene a las demás")
    void givenLockedSession_whenRefreshAnother_thenItIsNotBlocked() {
        // Given
        Account account = auth.account("ACTIVE");
        String locked = auth.login(account);
        String independent = auth.login(account);
        // When + Then
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            lockFamily(locked);
            assertThat(auth.refreshAsync(independent).orTimeout(10, TimeUnit.SECONDS).join().status())
                    .isEqualTo(200);
        });
    }

    @Test
    @DisplayName(value = "Los bloqueos del usuario no detienen a otros usuarios ni a sus otras sesiones")
    void givenLockedUser_whenRefreshOthers_thenTheyAreNotBlocked() {
        // Given
        Account account = auth.account("ACTIVE");
        String session = auth.login(account);
        String otherSession = auth.login(auth.account("ACTIVE"));
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        // When + Then
        transaction.executeWithoutResult(status -> {
            userRepository.findLockedById(account.id());
            assertThat(auth.refreshAsync(otherSession).orTimeout(10, TimeUnit.SECONDS).join().status())
                    .isEqualTo(200);
        });
        transaction.executeWithoutResult(status -> {
            userRepository.findSharedById(account.id());
            assertThat(auth.refreshAsync(session).orTimeout(10, TimeUnit.SECONDS).join().status())
                    .isEqualTo(200);
        });
    }

    @Test
    @DisplayName(value = "Logout es idempotente y siempre elimina la cookie")
    void givenAnyToken_whenLogout_thenAlwaysDeletesTheCookie() {
        // Given
        Account account = auth.account("ACTIVE");
        String valid = auth.login(account);
        String expired = auth.login(account);
        auth.expire(expired);
        String rotated = auth.login(account);
        String successor = auth.refresh(rotated).cookie(REFRESH);
        String untouched = auth.login(account);
        // When + Then
        for (String token : new String[]{valid, valid, expired, rotated, "desconocido", null}) {
            Response response = auth.logoutAsync(token).join();
            assertThat(response.status()).isEqualTo(204);
            assertThat(response.setCookie(REFRESH))
                    .contains(REFRESH + "=;", "Max-Age=0", "Path=/", "HttpOnly", "Secure", "SameSite=");
        }
        assertThat(auth.activeTokens(valid)).isZero();
        assertThat(auth.isRevoked(successor)).isTrue();
        assertThat(auth.refresh(untouched).status()).isEqualTo(200);
    }

    @Test
    @DisplayName(value = "Un error interno al renovar responde 500 y conserva la sesión")
    void givenInternalFailure_whenRefresh_thenKeepsTheSession() {
        // Given
        String session = auth.login(auth.account("ACTIVE"));
        doThrow(new IllegalStateException("fallo simulado")).doCallRealMethod().when(jwtService).generate(any());
        // When
        Response failed = auth.refresh(session);
        // Then
        assertThat(failed.status()).isEqualTo(500);
        assertThat(failed.body().toString()).doesNotContain("fallo simulado", "trace");
        assertThat(failed.cookies()).isEmpty();
        assertThat(auth.isRevoked(session)).isFalse();
        assertThat(auth.tokensInFamily(session)).isEqualTo(1);
        assertThat(auth.refresh(session).status()).isEqualTo(200);
    }

    @Test
    @DisplayName(value = "La limpieza conserva el token que bloquea a una familia viva")
    void givenExpiredTokens_whenCleanup_thenKeepsTheLockOfLiveFamilies() {
        // Given
        Account account = auth.account("ACTIVE");
        String oldest = auth.login(account);
        String middle = auth.refresh(oldest).cookie(REFRESH);
        String current = auth.refresh(middle).cookie(REFRESH);
        String dead = auth.login(account);
        auth.expire(oldest);
        auth.expire(middle);
        auth.expire(dead);
        // When
        refreshTokenService.deleteAllExpiredTokens();
        // Then
        assertThat(auth.exists(oldest)).isTrue();
        assertThat(auth.exists(middle)).isFalse();
        assertThat(auth.exists(dead)).isFalse();
        assertThat(auth.refresh(current).status()).isEqualTo(200);
    }

    private void lockFamily(String token) {
        refreshTokenRepository.findFirstByFamilyIdOrderByCreatedAtAscIdAsc(auth.familyOf(token));
    }

    private List<Response> whileFamilyLocked(String token, List<Supplier<CompletableFuture<Response>>> requests) {
        return locks.whileLocked(() -> lockFamily(token), () -> {
        }, requests);
    }

}
