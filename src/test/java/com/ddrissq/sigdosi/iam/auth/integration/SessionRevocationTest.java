package com.ddrissq.sigdosi.iam.auth.integration;

import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.auth.mail.service.AuthMailService;
import com.ddrissq.sigdosi.iam.auth.support.AuthFlows;
import com.ddrissq.sigdosi.iam.auth.support.AuthFlows.Account;
import com.ddrissq.sigdosi.iam.auth.support.AuthFlows.Response;
import com.ddrissq.sigdosi.iam.user.dto.UserUpdateRequest;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.iam.user.service.UserService;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static com.ddrissq.sigdosi.iam.auth.support.AuthFlows.FLOW;
import static com.ddrissq.sigdosi.iam.auth.support.AuthFlows.REFRESH;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@RequiredArgsConstructor
@IntegrationTest
class SessionRevocationTest {

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final HashService hashService;
    private final PlatformTransactionManager transactionManager;
    private final UserService userService;
    private final UserRepository userRepository;

    @MockitoBean
    private AuthMailService mailService;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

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
        executor.shutdownNow();
        assertThat(executor.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        auth.api().close();
    }

    @Test
    @DisplayName(value = "Un usuario deshabilitado no obtiene ni renueva credenciales")
    void givenDisabledUser_whenAuthenticate_thenGetsNoCredentials() {
        // Given
        Account account = auth.account("ACTIVE");
        String session = auth.login(account);
        String resetToken = auth.requestPasswordReset(account);
        String flowBeforeDisabling = auth.identify(account).cookie(FLOW);
        String hash = auth.passwordHash(account);
        disable(account);
        clearInvocations(mailService);
        // When
        Response identified = auth.identify(account);
        // Then
        assertThat(identified.status()).isEqualTo(200);
        assertThat(identified.body().get("nextStep").asString()).isEqualTo("PASSWORD");
        String flow = identified.cookie(FLOW);
        auth.assertError(auth.passwordLogin(flow, "incorrecta"), 401, "CREDENTIALS_INVALID");
        auth.assertError(auth.passwordLogin(flow, PASSWORD), 401, "AUTHENTICATION_DISABLED");
        auth.assertError(auth.refresh(session), 401, "AUTHENTICATION_DISABLED");
        assertThat(auth.tokensInFamily(session)).isEqualTo(1);
        auth.assertError(auth.setupPassword(resetToken), 401, "AUTHENTICATION_DISABLED");
        assertThat(auth.passwordHash(account)).isEqualTo(hash);
        assertThat(auth.forgotPasswordAsync(flowBeforeDisabling).join().status()).isEqualTo(204);
        verify(mailService, never()).sendPasswordSetupMail(any());
    }

    @Test
    @DisplayName(value = "Un usuario pendiente configura su contraseña e inicia sesión")
    void givenPendingUser_whenSetupPassword_thenBecomesActive() {
        // Given
        Account account = auth.account("PENDING");
        clearInvocations(mailService);
        assertThat(auth.identify(account).body().get("nextStep").asString()).isEqualTo("CHECK_MAIL");
        // When
        Response setup = auth.setupPassword(auth.lastMailedToken());
        // Then
        assertThat(setup.status()).isEqualTo(200);
        assertThat(auth.refresh(setup.cookie(REFRESH)).status()).isEqualTo(200);
        assertThat(auth.status(account)).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName(value = "Deshabilitar revoca todas las sesiones y habilitar no las recupera")
    void givenSessions_whenDisableAndEnable_thenTheyStayRevoked() {
        // Given
        Account account = auth.account("ACTIVE");
        Account other = auth.account("ACTIVE");
        String first = auth.login(account);
        String second = auth.refresh(auth.login(account)).cookie(REFRESH);
        String untouched = auth.login(other);
        // When
        changeStatus(account, UserStatus.DISABLED);
        // Then
        assertThat(auth.activeSessions(account)).isZero();
        assertThat(auth.activeSessions(other)).isEqualTo(1);
        changeStatus(account, UserStatus.ACTIVE);
        auth.assertError(auth.refresh(first), 401, "CREDENTIALS_INVALID");
        auth.assertError(auth.refresh(second), 401, "CREDENTIALS_INVALID");
        assertThat(auth.refresh(untouched).status()).isEqualTo(200);
        assertThat(auth.refresh(auth.login(account)).status()).isEqualTo(200);
    }

    @Test
    @DisplayName(value = "Habilitar revoca las sesiones que quedaron de antes")
    void givenLeftoverSessions_whenEnable_thenRevokesThem() {
        // Given
        Account account = auth.account("ACTIVE");
        String session = auth.login(account);
        disable(account);
        // When
        changeStatus(account, UserStatus.ACTIVE);
        // Then
        auth.assertError(auth.refresh(session), 401, "CREDENTIALS_INVALID");
    }

    @Test
    @DisplayName(value = "Si la deshabilitación falla no se revoca nada")
    void givenFailingUpdate_whenDisable_thenRevokesNothing() {
        // Given
        Account account = auth.account("ACTIVE");
        Account other = auth.account("ACTIVE");
        String session = auth.login(account);
        UUID admin = TestAccounts.admin(jdbc);
        UserUpdateRequest request = UserUpdateRequest.builder()
                .status(UserStatus.DISABLED)
                .email(other.email())
                .build();
        // When + Then
        assertThatThrownBy(() -> TestAccounts.actingAs(admin, () -> userService.update(account.id(), request)))
                .isInstanceOf(ResourceAlreadyExistsException.class);
        assertThat(auth.status(account)).isEqualTo("ACTIVE");
        assertThat(auth.refresh(session).status()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName(value = "Deshabilitar mientras se renueva no deja sesiones vivas")
    void givenSession_whenDisableDuringRefresh_thenLeavesNoActiveSessions(boolean refreshFirst) {
        // Given
        Account account = auth.account("ACTIVE");
        String session = auth.login(account);
        Supplier<CompletableFuture<Response>> refresh = () -> auth.refreshAsync(session);
        Supplier<CompletableFuture<Response>> disable = () -> disableAsync(account);
        // When
        List<Response> responses = whileUserLocked(account,
                refreshFirst ? List.of(refresh, disable) : List.of(disable, refresh));
        // Then
        assertThat(responses).extracting(Response::status)
                .containsExactly(refreshFirst ? new Integer[]{200, 200} : new Integer[]{200, 401});
        assertThat(auth.activeSessions(account)).isZero();
        assertThat(auth.status(account)).isEqualTo("DISABLED");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName(value = "Deshabilitar mientras se inicia sesión no deja sesiones vivas")
    void givenFlowToken_whenDisableDuringLogin_thenLeavesNoActiveSessions(boolean loginFirst) {
        // Given
        Account account = auth.account("ACTIVE");
        String flow = auth.identify(account).cookie(FLOW);
        Supplier<CompletableFuture<Response>> login = () -> auth.loginAsync(flow);
        Supplier<CompletableFuture<Response>> disable = () -> disableAsync(account);
        // When
        List<Response> responses = whileUserLocked(account,
                loginFirst ? List.of(login, disable) : List.of(disable, login));
        // Then
        assertThat(responses).extracting(Response::status)
                .containsExactly(loginFirst ? new Integer[]{200, 200} : new Integer[]{200, 401});
        assertThat(auth.activeSessions(account)).isZero();
    }

    private void disable(Account account) {
        jdbc.update("UPDATE user_account SET status = 'DISABLED' WHERE id = ?", account.id());
    }

    private void changeStatus(Account account, UserStatus status) {
        UUID admin = TestAccounts.admin(jdbc);
        TestAccounts.actingAs(admin,
                () -> userService.update(account.id(), UserUpdateRequest.builder().status(status).build()));
    }

    private CompletableFuture<Response> disableAsync(Account account) {
        return CompletableFuture.supplyAsync(() -> {
            changeStatus(account, UserStatus.DISABLED);
            return new Response(200, null, List.of());
        }, executor);
    }

    private List<Response> whileUserLocked(Account account, List<Supplier<CompletableFuture<Response>>> requests) {
        return locks.whileLocked(() -> userRepository.findLockedById(account.id()), () -> {
        }, requests);
    }

}
