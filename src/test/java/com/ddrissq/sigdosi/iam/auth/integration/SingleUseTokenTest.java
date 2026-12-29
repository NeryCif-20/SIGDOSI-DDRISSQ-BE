package com.ddrissq.sigdosi.iam.auth.integration;

import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.auth.mail.service.AuthMailService;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.service.PasswordTokenService;
import com.ddrissq.sigdosi.iam.auth.support.AuthFlows;
import com.ddrissq.sigdosi.iam.auth.support.AuthFlows.Account;
import com.ddrissq.sigdosi.iam.auth.support.AuthFlows.Response;
import com.ddrissq.sigdosi.iam.security.jwt.service.JwtService;
import com.ddrissq.sigdosi.iam.user.error.UserErrorDescriptor;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;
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

    @MockitoSpyBean
    private PasswordTokenService passwordTokenService;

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

    @Test
    @DisplayName(value = "Identificarse mientras cambia el correo no envía un enlace a la dirección anterior")
    void givenEmailChange_whenIdentifyConcurrently_thenOldAddressGetsNoToken() {
        // Given
        Account account = auth.account("PENDING");
        UUID admin = TestAccounts.admin(jdbc);
        Map<String, Object> change = Map.of("email", newEmail(), "firstName", "Corregido");
        auth.identify(account);
        clearInvocations(mailService);
        // When
        // El perfil retenido deja la actualización escrita y sin confirmar.
        List<Response> responses = locks.whileLocked(
                () -> jdbc.queryForList("SELECT id FROM user_profile WHERE user_account_id = ? FOR UPDATE",
                        account.id()),
                () -> {
                },
                List.of(
                        () -> auth.updateUserAsync(admin, account, change),
                        () -> auth.identifyAsync(account)));
        // Then
        assertThat(activePasswordTokens(account)).isZero();
        assertThat(responses).extracting(Response::status).containsExactly(200, 404);
        verify(mailService, never()).sendPasswordSetupMail(any());
    }

    @Test
    @DisplayName(value = "Tras cambiar el correo de un pendiente solo sirve la invitación nueva")
    void givenPendingUser_whenEmailChanges_thenOnlyTheNewInvitationActivates() {
        // Given
        Account account = auth.account("PENDING");
        UUID admin = TestAccounts.admin(jdbc);
        String oldToken = passwordSetupToken(account, "PENDING");
        Account moved = new Account(account.id(), newEmail());
        // When
        Response update = auth.updateUser(admin, account, Map.of("status", "PENDING", "email", moved.email()));
        // Then
        assertThat(update.status()).isEqualTo(200);
        auth.assertError(auth.setupPassword(oldToken), 401, "CREDENTIALS_INVALID");
        assertThat(auth.status(account)).isEqualTo("PENDING");
        assertThat(auth.setupPassword(passwordSetupToken(moved, "PENDING")).status()).isEqualTo(200);
        assertThat(auth.status(account)).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName(value = "El perfil propio solo revoca los enlaces si el correo cambia de verdad")
    void givenResetToken_whenUpdateOwnEmail_thenOnlyARealChangeRevokesIt() {
        // Given
        Account account = auth.account("ACTIVE");
        String token = auth.requestPasswordReset(account);
        // When + Then
        assertThat(auth.updateProfile(account,
                Map.of("email", account.email().toUpperCase(), "firstName", "Propio")).status()).isEqualTo(200);
        assertThat(activePasswordTokens(account)).isEqualTo(1);
        assertThat(auth.updateProfile(account, Map.of("email", newEmail())).status()).isEqualTo(200);
        assertThat(activePasswordTokens(account)).isZero();
        auth.assertError(auth.setupPassword(token), 401, "CREDENTIALS_INVALID");
    }

    @Test
    @DisplayName(value = "Un correo ajeno escrito en mayúsculas se rechaza sin revocar el enlace")
    void givenTakenEmailInUpperCase_whenUpdate_thenKeepsTheToken() {
        // Given
        Account account = auth.account("PENDING");
        Account other = auth.account("ACTIVE");
        UUID admin = TestAccounts.admin(jdbc);
        String token = passwordSetupToken(account, "PENDING");
        // When
        Response update = auth.updateUser(admin, account, Map.of("email", other.email().toUpperCase()));
        // Then
        assertThat(update.status()).isEqualTo(409);
        assertThat(email(account)).isEqualTo(account.email());
        assertThat(auth.setupPassword(token).status()).isEqualTo(200);
    }

    @Test
    @DisplayName(value = "El rechazo del estado pendiente de un usuario activo no revoca sus enlaces")
    void givenActiveUserWithToken_whenUpdateWithPendingStatus_thenKeepsEverything() {
        // Given
        Account account = auth.account("ACTIVE");
        UUID admin = TestAccounts.admin(jdbc);
        auth.requestPasswordReset(account);
        // When
        Response update = auth.updateUser(admin, account, Map.of("status", "PENDING", "email", newEmail()));
        // Then
        auth.assertError(update, 400, UserErrorDescriptor.STATUS_NOT_ALLOWED.code());
        assertThat(email(account)).isEqualTo(account.email());
        assertThat(activePasswordTokens(account)).isEqualTo(1);
    }

    @Test
    @DisplayName(value = "Un fallo al revocar deshace también el cambio de correo")
    void givenFailureAfterRevoking_whenUpdateEmail_thenNothingChanges() {
        // Given
        Account account = auth.account("PENDING");
        UUID admin = TestAccounts.admin(jdbc);
        String token = passwordSetupToken(account, "PENDING");
        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalStateException("fallo simulado");
        }).when(passwordTokenService).revokeAllByUser(account.id());
        // When
        Response update = auth.updateUser(admin, account, Map.of("email", newEmail()));
        // Then
        assertThat(update.status()).isEqualTo(500);
        assertThat(email(account)).isEqualTo(account.email());
        assertThat(auth.setupPassword(token).status()).isEqualTo(200);
    }

    @Test
    @DisplayName(value = "Si el correo cambia antes de la activación, el enlace anterior ya no activa")
    void givenPendingUpdate_whenActivateConcurrently_thenTheOldTokenIsRejected() {
        // Given
        Account account = auth.account("PENDING");
        UUID admin = TestAccounts.admin(jdbc);
        String token = passwordSetupToken(account, "PENDING");
        Map<String, Object> change = Map.of("status", "PENDING", "email", newEmail());
        // When
        List<Response> responses = whileUserLocked(account, List.of(
                () -> auth.updateUserAsync(admin, account, change),
                () -> auth.setupPasswordAsync(token)));
        // Then
        assertThat(responses).extracting(Response::status).containsExactly(200, 401);
        assertThat(auth.status(account)).isEqualTo("PENDING");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName(value = "Si la cuenta se activa antes, la edición que la creía pendiente se rechaza entera")
    void givenActivationFirst_whenUpdateAsPending_thenNothingIsPersisted(boolean managesStatus) {
        // Given
        Account account = auth.account("PENDING");
        List<String> permissions = managesStatus
                ? List.of("USERS_UPDATE", "USER_STATUS_UPDATE")
                : List.of("USERS_UPDATE");
        UUID actor = TestAccounts.user(jdbc, TestAccounts.role(jdbc, permissions));
        UUID newRole = TestAccounts.role(jdbc, List.of());
        String role = column("SELECT role_id FROM user_account WHERE id = ?", account);
        String token = passwordSetupToken(account, "PENDING");
        Map<String, Object> change = Map.of(
                "status", "PENDING", "email", newEmail(), "role", newRole, "firstName", "Cambiado");
        // When
        List<Response> responses = whileUserLocked(account, List.of(
                () -> auth.setupPasswordAsync(token),
                () -> auth.updateUserAsync(actor, account, change)));
        // Then
        assertThat(responses.getFirst().status()).isEqualTo(200);
        if (managesStatus) {
            auth.assertError(responses.getLast(), 400, UserErrorDescriptor.STATUS_NOT_ALLOWED.code());
        } else {
            auth.assertError(responses.getLast(), 403, "ACCESS_DENIED");
        }
        assertThat(auth.status(account)).isEqualTo("ACTIVE");
        assertThat(email(account)).isEqualTo(account.email());
        assertThat(column("SELECT role_id FROM user_account WHERE id = ?", account)).isEqualTo(role);
        assertThat(column("SELECT first_name FROM user_profile WHERE user_account_id = ?", account))
                .isEqualTo("Prueba");
    }

    private String email(Account account) {
        return column("SELECT email FROM user_account WHERE id = ?", account);
    }

    private String column(String query, Account account) {
        return jdbc.queryForObject(query, String.class, account.id());
    }

    private String newEmail() {
        return "nuevo-" + UUID.randomUUID() + "@example.test";
    }

    private int activePasswordTokens(Account account) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM password_token WHERE user_account_id = ? AND revoked_at IS NULL",
                Integer.class, account.id());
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
