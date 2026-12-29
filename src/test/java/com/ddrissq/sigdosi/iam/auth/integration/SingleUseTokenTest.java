package com.ddrissq.sigdosi.iam.auth.integration;

import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.auth.mail.service.AuthMailService;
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
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import static com.ddrissq.sigdosi.iam.auth.support.AuthFlows.FLOW;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@RequiredArgsConstructor
@IntegrationTest
class SingleUseTokenTest {

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final HashService hashService;
    private final PlatformTransactionManager transactionManager;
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
    @DisplayName(value = "El token de login solo se consume una vez")
    void givenFlowToken_whenUsedConcurrently_thenSucceedsOnce() {
        // Given
        Account account = auth.account("ACTIVE");
        String flow = auth.identify(account).cookie(FLOW);
        auth.assertError(auth.passwordLogin(flow, "incorrecta"), 401, "CREDENTIALS_INVALID");
        // When
        List<Response> responses = whileUserLocked(account,
                List.of(() -> auth.loginAsync(flow), () -> auth.loginAsync(flow)));
        // Then
        assertThat(responses).extracting(Response::status).containsExactlyInAnyOrder(200, 401);
        assertThat(auth.activeSessions(account)).isEqualTo(1);
        auth.assertError(auth.passwordLogin(flow, PASSWORD), 401, "CREDENTIALS_INVALID");
        auth.assertError(auth.forgotPasswordAsync(flow).join(), 401, "CREDENTIALS_INVALID");
    }

    @Test
    @DisplayName(value = "La recuperación solo se solicita una vez por token de login")
    void givenFlowToken_whenForgotPasswordConcurrently_thenSendsOneMail() {
        // Given
        Account account = auth.account("ACTIVE");
        String flow = auth.identify(account).cookie(FLOW);
        Supplier<CompletableFuture<Response>> forgot = () -> auth.forgotPasswordAsync(flow);
        clearInvocations(mailService);
        // When
        List<Response> responses = whileUserLocked(account, List.of(forgot, forgot));
        // Then
        assertThat(responses).extracting(Response::status).containsExactlyInAnyOrder(204, 401);
        verify(mailService).sendPasswordSetupMail(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "ACTIVE"})
    @DisplayName(value = "El token de contraseña solo se consume una vez")
    void givenPasswordToken_whenUsedConcurrently_thenSucceedsOnce(String initialStatus) {
        // Given
        Account account = auth.account(initialStatus);
        String token = passwordSetupToken(account, initialStatus);
        // When
        List<Response> responses = whileUserLocked(account,
                List.of(() -> auth.setupPasswordAsync(token), () -> auth.setupPasswordAsync(token)));
        // Then
        assertThat(responses).extracting(Response::status).containsExactlyInAnyOrder(200, 401);
        assertThat(auth.activeSessions(account)).isEqualTo(1);
        auth.assertError(auth.setupPassword(token), 401, "CREDENTIALS_INVALID");
    }

    @Test
    @DisplayName(value = "Un fallo a mitad de la operación no consume el token")
    void givenFailureMidway_whenRetry_thenTokenIsStillUsable() {
        // Given
        Account account = auth.account("PENDING");
        String token = passwordSetupToken(account, "PENDING");
        String hash = auth.passwordHash(account);
        doThrow(new IllegalStateException("fallo simulado")).doCallRealMethod().when(jwtService).generate(any());
        // When + Then
        assertThat(auth.setupPassword(token).status()).isEqualTo(500);
        assertThat(auth.passwordHash(account)).isEqualTo(hash);
        assertThat(auth.status(account)).isEqualTo("PENDING");
        assertThat(auth.activeSessions(account)).isZero();
        assertThat(auth.setupPassword(token).status()).isEqualTo(200);

        String flow = auth.identify(account).cookie(FLOW);
        doThrow(new IllegalStateException("fallo simulado")).doCallRealMethod().when(jwtService).generate(any());
        assertThat(auth.passwordLogin(flow, PASSWORD).status()).isEqualTo(500);
        assertThat(auth.passwordLogin(flow, PASSWORD).status()).isEqualTo(200);
    }

    private String passwordSetupToken(Account account, String status) {
        if (status.equals("ACTIVE")) {
            return auth.requestPasswordReset(account);
        }
        clearInvocations(mailService);
        auth.identify(account);
        return auth.lastMailedToken();
    }

    private List<Response> whileUserLocked(Account account, List<Supplier<CompletableFuture<Response>>> requests) {
        return locks.whileLocked(() -> userRepository.findLockedById(account.id()), () -> {
        }, requests);
    }

}
