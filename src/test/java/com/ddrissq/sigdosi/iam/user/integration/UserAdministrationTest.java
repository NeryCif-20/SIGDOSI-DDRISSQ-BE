package com.ddrissq.sigdosi.iam.user.integration;

import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.iam.user.dto.UserCreateRequest;
import com.ddrissq.sigdosi.iam.user.dto.UserResponse;
import com.ddrissq.sigdosi.iam.user.error.UserErrorDescriptor;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.ddrissq.sigdosi.shared.support.TestLocks.ADMINISTRATION_LOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RequiredArgsConstructor
@IntegrationTest
class UserAdministrationTest {

    private static final List<String> DELEGATOR_PERMISSIONS = List.of(
            "ROLES_READ", "ROLES_CREATE", "ROLES_UPDATE", "ROLES_DELETE",
            "USERS_READ", "USERS_CREATE", "USERS_UPDATE", "USER_STATUS_UPDATE");

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager transactionManager;
    private final UserService userService;

    private TestApi api;
    private TestLocks locks;

    private enum Operation {
        CREATE_USER("USERS_CREATE"),
        UPDATE_USER("USERS_UPDATE"),
        CHANGE_USER_STATUS("USER_STATUS_UPDATE");

        private final String authority;

        Operation(String authority) {
            this.authority = authority;
        }
    }

    @BeforeEach
    void setUp() {
        api = new TestApi(environment, mapper, jwtEncoder);
        locks = new TestLocks(transactionManager, jdbc);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        api.close();
    }

    @Test
    @DisplayName(value = "Nadie puede administrar ni asignar permisos que no posee")
    void givenDelegator_whenExceedOwnPermissions_thenIsRejected() {
        // Given
        UUID delegatorRole = TestAccounts.role(jdbc, DELEGATOR_PERMISSIONS);
        UUID delegator = TestAccounts.user(jdbc, delegatorRole);
        String token = api.bearer(delegator);
        UUID admin = TestAccounts.admin(jdbc);
        UUID adminRole = jdbc.queryForObject("SELECT id FROM role WHERE name = 'Admin'", UUID.class);
        UUID lowRole = TestAccounts.role(jdbc, List.of());
        UUID low = TestAccounts.user(jdbc, lowRole);
        // When + Then
        api.assertError(patch(admin, token, Map.of("status", "DISABLED")), 403, "PRIVILEGE_EXCEEDED");
        api.assertError(patch(admin, token, Map.of("role", lowRole)), 403, "PRIVILEGE_EXCEEDED");
        api.assertError(patch(low, token, Map.of("role", adminRole)), 403, "PRIVILEGE_EXCEEDED");
        api.assertError(api.post("/users", token, newUser(adminRole)), 403, "PRIVILEGE_EXCEEDED");
        assertThat(api.post("/users", token, newUser(lowRole)).statusCode()).isEqualTo(201);
        api.assertError(patch(delegator, token, Map.of("status", "DISABLED")), 403, "SELF_MODIFICATION_FORBIDDEN");
        api.assertError(patch(delegator, token, Map.of("role", lowRole)), 403, "SELF_MODIFICATION_FORBIDDEN");
        assertThat(patch(delegator, token, Map.of("firstName", "Propio")).statusCode()).isEqualTo(200);
        assertThat(patch(low, token, Map.of("status", "DISABLED")).statusCode()).isEqualTo(200);
        assertThat(patch(admin, api.bearer(TestAccounts.admin(jdbc)), Map.of("status", "DISABLED")).statusCode())
                .isEqualTo(200);
    }

    @Test
    @DisplayName(value = "A un usuario con los mismos permisos solo se le puede desactivar o reactivar")
    void givenPeers_whenUpdate_thenOnlyStatusCanChange() {
        // Given
        UUID ownRole = TestAccounts.role(jdbc, DELEGATOR_PERMISSIONS);
        String token = api.bearer(TestAccounts.user(jdbc, ownRole));
        UUID colleague = TestAccounts.user(jdbc, ownRole);
        UUID peer = TestAccounts.user(jdbc, TestAccounts.role(jdbc, DELEGATOR_PERMISSIONS));
        UUID emptyRole = TestAccounts.role(jdbc, List.of());
        // When + Then
        for (UUID target : List.of(colleague, peer)) {
            String email = column("email", target);
            for (Map<String, Object> change : List.<Map<String, Object>>of(
                    Map.of("email", newEmail()),
                    Map.of("firstName", "Otro"),
                    Map.of("phoneNumber", ""),
                    Map.of("role", emptyRole),
                    Map.of("status", "DISABLED", "email", newEmail()))) {
                api.assertError(patch(target, token, change), 403, "PEER_MODIFICATION_FORBIDDEN");
            }
            assertThat(column("email", target)).isEqualTo(email);
            assertThat(column("status", target)).isEqualTo("ACTIVE");
            assertThat(patch(target, token, Map.of("status", "DISABLED")).statusCode()).isEqualTo(200);
            api.assertError(patch(target, token, Map.of("firstName", "Otro")), 403, "PEER_MODIFICATION_FORBIDDEN");
            assertThat(patch(target, token, Map.of("status", "ACTIVE")).statusCode()).isEqualTo(200);
        }
        UUID admin = TestAccounts.admin(jdbc);
        api.assertError(patch(TestAccounts.admin(jdbc), api.bearer(admin), Map.of("email", newEmail())),
                403, "PEER_MODIFICATION_FORBIDDEN");
    }

    @Test
    @DisplayName(value = "Los subordinados y el perfil propio se administran hasta que pasan a ser pares")
    void givenSubordinates_whenTheyBecomePeers_thenDataIsProtected() {
        // Given
        String token = api.bearer(TestAccounts.user(jdbc, TestAccounts.role(jdbc, DELEGATOR_PERMISSIONS)));
        UUID low = TestAccounts.user(jdbc, TestAccounts.role(jdbc, List.of("USERS_READ", "USERS_UPDATE")));
        UUID emptyRole = TestAccounts.role(jdbc, List.of());
        UUID nobody = TestAccounts.user(jdbc, emptyRole);
        // When + Then
        for (UUID target : List.of(low, nobody)) {
            assertThat(patch(target, token, Map.of("email", newEmail())).statusCode()).isEqualTo(200);
        }
        assertThat(api.patch("/users/me", token, Map.of("email", newEmail())).statusCode()).isEqualTo(200);
        assertThat(patch(low, token, Map.of("role", emptyRole)).statusCode()).isEqualTo(200);
        DELEGATOR_PERMISSIONS.forEach(authority -> TestAccounts.grant(jdbc, emptyRole, authority));
        api.assertError(patch(low, token, Map.of("firstName", "Ya es par")), 403, "PEER_MODIFICATION_FORBIDDEN");
    }

    @Test
    @DisplayName(value = "Editar un usuario y cambiar su estado son permisos independientes")
    void givenSeparatePermissions_whenUpdate_thenEachOnlyAllowsItsChange() {
        // Given
        UUID target = userWith();
        String editor = api.bearer(userWith("USERS_UPDATE"));
        String statusManager = api.bearer(userWith("USER_STATUS_UPDATE"));
        // When + Then
        assertThat(patch(target, editor, Map.of("firstName", "Editado")).statusCode()).isEqualTo(200);
        api.assertError(patch(target, editor, Map.of("status", "DISABLED")), 403, "ACCESS_DENIED");
        api.assertError(patch(target, statusManager, Map.of("firstName", "No")), 403, "ACCESS_DENIED");
        assertThat(patch(target, statusManager, Map.of("status", "DISABLED")).statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName(value = "Un usuario pendiente se edita respetando la delegación y sin cambiar de estado")
    void givenPendingUser_whenAdministered_thenDelegationStillApplies() {
        // Given
        UUID target = userWith();
        jdbc.update("UPDATE user_account SET status = 'PENDING' WHERE id = ?", target);
        String editor = api.bearer(userWith("USERS_UPDATE", "USERS_READ"));
        String statusManager = api.bearer(userWith("USERS_UPDATE", "USERS_READ", "USER_STATUS_UPDATE"));
        UUID allowedRole = TestAccounts.role(jdbc, List.of("USERS_READ"));
        UUID exceedingRole = TestAccounts.role(jdbc, List.of("USERS_CREATE"));
        String number = phoneNumber();
        // When + Then
        assertThat(patch(target, editor, Map.of(
                "status", "PENDING", "lastName", "Pendiente", "phoneNumber", number, "role", allowedRole))
                .statusCode()).isEqualTo(200);
        api.assertError(patch(target, editor, Map.of("role", exceedingRole, "firstName", "No")),
                403, "PRIVILEGE_EXCEEDED");
        api.assertError(patch(target, editor, Map.of("status", "ACTIVE")), 403, "ACCESS_DENIED");
        for (String status : List.of("ACTIVE", "DISABLED")) {
            api.assertError(patch(target, statusManager, Map.of("status", status, "firstName", "No")),
                    400, UserErrorDescriptor.STATUS_NOT_ALLOWED.code());
        }
        assertThat(column("status", target)).isEqualTo("PENDING");
        assertThat(column("role_id", target)).isEqualTo(allowedRole.toString());
        assertThat(phone(target)).isEqualTo(number);
        assertThat(jdbc.queryForObject(
                "SELECT first_name FROM user_profile WHERE user_account_id = ?", String.class, target))
                .isEqualTo("Prueba");
    }

    @Test
    @DisplayName(value = "Dos administradores que se deshabilitan a la vez no dejan el sistema sin ninguno")
    void givenTwoAdmins_whenDisableEachOther_thenOneStaysActive() {
        // Given
        UUID first = TestAccounts.admin(jdbc);
        UUID second = TestAccounts.admin(jdbc);
        Map<String, Object> disabled = Map.of("status", "DISABLED");
        String firstToken = api.bearer(first);
        String secondToken = api.bearer(second);
        // When
        List<Integer> statuses = whileAdministrationLocked(() -> {
        }, List.of(
                () -> send("PATCH", "/users/" + second, firstToken, disabled),
                () -> send("PATCH", "/users/" + first, secondToken, disabled)));
        // Then
        assertThat(statuses).containsExactlyInAnyOrder(200, 403);
        assertThat(List.of(column("status", first), column("status", second)))
                .containsExactlyInAnyOrder("ACTIVE", "DISABLED");
    }

    @ParameterizedTest
    @EnumSource(value = Operation.class)
    @DisplayName(value = "Un actor deshabilitado mientras espera el bloqueo no completa la operación")
    void givenWaitingActor_whenDisabled_thenOperationIsRejected(Operation operation) {
        // When + Then
        assertRejectedAfter(operation,
                actor -> jdbc.update("UPDATE user_account SET status = 'DISABLED' WHERE id = ?", actor));
    }

    @ParameterizedTest
    @EnumSource(value = Operation.class)
    @DisplayName(value = "Un actor que pierde el permiso mientras espera el bloqueo no completa la operación")
    void givenWaitingActor_whenRevoked_thenOperationIsRejected(Operation operation) {
        // Given
        UUID emptyRole = TestAccounts.role(jdbc, List.of());
        // When + Then
        assertRejectedAfter(operation,
                actor -> jdbc.update("UPDATE user_account SET role_id = ? WHERE id = ?", emptyRole, actor));
    }

    @Test
    @DisplayName(value = "Un usuario que pasa a ser par mientras se espera el bloqueo queda protegido")
    void givenWaitingUpdate_whenTargetBecomesPeer_thenIsRejected() {
        // Given
        UUID actor = userWith("USERS_UPDATE");
        UUID target = userWith();
        UUID peerRole = TestAccounts.role(jdbc, List.of("USERS_UPDATE"));
        String email = column("email", target);
        String token = api.bearer(actor);
        Map<String, Object> body = Map.of("email", newEmail());
        // When
        List<Integer> statuses = whileAdministrationLocked(
                () -> jdbc.update("UPDATE user_account SET role_id = ? WHERE id = ?", peerRole, target),
                List.of(() -> send("PATCH", "/users/" + target, token, body)));
        // Then
        assertThat(statuses).containsExactly(403);
        assertThat(column("email", target)).isEqualTo(email);
    }

    @Test
    @DisplayName(value = "Varios usuarios sin teléfono pueden crearse, editarse y cambiar de estado")
    void givenUsersWithoutPhone_whenAdministered_thenPhoneStaysEmpty() {
        // Given
        UUID first = create(null).id();
        UUID second = create(null).id();
        activate(first);
        String admin = api.bearer(TestAccounts.admin(jdbc));
        // When + Then
        assertThat(patch(first, admin, Map.of("status", "DISABLED", "firstName", "Editado")).statusCode())
                .isEqualTo(200);
        assertThat(patch(first, admin, Map.of("status", "ACTIVE")).statusCode()).isEqualTo(200);
        assertThat(patchMe(second, Map.of("lastName", "Editado"))).isEqualTo(200);
        assertThat(phone(first)).isNull();
        assertThat(phone(second)).isNull();
    }

    @Test
    @DisplayName(value = "Omitir o enviar null conserva el teléfono y una cadena vacía lo elimina")
    void givenPhone_whenOmittedNullOrEmpty_thenOnlyEmptyRemovesIt() {
        // Given
        String number = phoneNumber();
        UUID user = create(number).id();
        activate(user);
        String admin = api.bearer(TestAccounts.admin(jdbc));
        Map<String, Object> nullPhone = new HashMap<>();
        nullPhone.put("status", "ACTIVE");
        nullPhone.put("phoneNumber", null);
        // When + Then
        assertThat(patch(user, admin, Map.of("status", "ACTIVE", "firstName", "Otro")).statusCode()).isEqualTo(200);
        assertThat(patch(user, admin, nullPhone).statusCode()).isEqualTo(200);
        assertThat(phone(user)).isEqualTo(number);
        assertThat(patch(user, admin, Map.of("status", "ACTIVE", "phoneNumber", number)).statusCode()).isEqualTo(200);
        assertThat(phone(user)).isEqualTo(number);
        assertThat(patch(user, admin, Map.of("status", "ACTIVE", "phoneNumber", "")).statusCode()).isEqualTo(200);
        assertThat(phone(user)).isNull();

        String replacement = phoneNumber();
        assertThat(patchMe(user, Map.of("phoneNumber", replacement))).isEqualTo(200);
        assertThat(patchMe(user, Map.of("firstName", "Propio"))).isEqualTo(200);
        assertThat(phone(user)).isEqualTo(replacement);
        assertThat(patchMe(user, Map.of("phoneNumber", ""))).isEqualTo(200);
        assertThat(phone(user)).isNull();
    }

    @Test
    @DisplayName(value = "Un teléfono usado por otro usuario se rechaza")
    void givenTakenPhone_whenUsedAgain_thenIsRejected() {
        // Given
        String taken = phoneNumber();
        create(taken);
        UUID user = create(null).id();
        activate(user);
        String admin = api.bearer(TestAccounts.admin(jdbc));
        // When + Then
        assertThatThrownBy(() -> create(taken)).isInstanceOf(ResourceAlreadyExistsException.class);
        assertThat(patch(user, admin, Map.of("status", "ACTIVE", "phoneNumber", taken)).statusCode())
                .isEqualTo(409);
        assertThat(patchMe(user, Map.of("phoneNumber", taken))).isEqualTo(409);
        assertThat(phone(user)).isNull();
    }

    private void assertRejectedAfter(Operation operation, Consumer<UUID> change) {
        // Given
        UUID actor = userWith(operation.authority);
        UUID targetRole = TestAccounts.role(jdbc, List.of());
        UUID target = TestAccounts.user(jdbc, targetRole);
        String token = api.bearer(actor);
        String method = operation == Operation.CREATE_USER ? "POST" : "PATCH";
        String path = operation == Operation.CREATE_USER ? "/users" : "/users/" + target;
        Map<String, Object> body = switch (operation) {
            case CREATE_USER -> newUser(targetRole);
            case UPDATE_USER -> Map.of("firstName", "Cambiado");
            case CHANGE_USER_STATUS -> Map.of("status", "DISABLED");
        };
        int users = count("user_account");
        // When
        List<Integer> statuses = whileAdministrationLocked(() -> change.accept(actor),
                List.of(() -> send(method, path, token, body)));
        // Then
        assertThat(statuses).containsExactly(403);
        assertThat(count("user_account")).isEqualTo(users);
        assertThat(column("status", target)).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject(
                "SELECT first_name FROM user_profile WHERE user_account_id = ?", String.class, target))
                .isEqualTo("Prueba");
    }

    private List<Integer> whileAdministrationLocked(
            Runnable change,
            List<Supplier<CompletableFuture<Integer>>> requests) {
        return locks.whileLocked(() -> jdbc.queryForList(ADMINISTRATION_LOCK), change, requests);
    }

    private CompletableFuture<Integer> send(String method, String path, String token, Map<String, Object> body) {
        return api.sendAsync(method, path, token, body).thenApply(HttpResponse::statusCode);
    }

    private HttpResponse<String> patch(UUID user, String token, Map<String, Object> body) {
        return api.patch("/users/" + user, token, body);
    }

    private int patchMe(UUID user, Map<String, Object> body) {
        return api.patch("/users/me", api.bearer(user), body).statusCode();
    }

    private UserResponse create(String phoneNumber) {
        UUID admin = TestAccounts.admin(jdbc);
        Map<String, Object> data = newUser(TestAccounts.role(jdbc, List.of()));
        return TestAccounts.actingAs(admin, () -> userService.create(UserCreateRequest.builder()
                .role((UUID) data.get("role"))
                .email((String) data.get("email"))
                .cui((String) data.get("cui"))
                .firstName("Prueba")
                .lastName("Teléfono")
                .phoneNumber(phoneNumber)
                .build()));
    }

    private Map<String, Object> newUser(UUID role) {
        String cui = String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000_000L, 9_999_999_999_999L));
        return Map.of(
                "role", role,
                "email", newEmail(),
                "cui", cui,
                "firstName", "Nuevo",
                "lastName", "Usuario");
    }

    private String newEmail() {
        return "nuevo-" + UUID.randomUUID() + "@example.test";
    }

    private String phoneNumber() {
        return String.valueOf(ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999));
    }

    private UUID userWith(String... authorities) {
        return TestAccounts.user(jdbc, TestAccounts.role(jdbc, List.of(authorities)));
    }

    private void activate(UUID user) {
        jdbc.update("UPDATE user_account SET status = 'ACTIVE' WHERE id = ?", user);
    }

    private String column(String column, UUID user) {
        return jdbc.queryForObject("SELECT " + column + " FROM user_account WHERE id = ?", String.class, user);
    }

    private String phone(UUID user) {
        return jdbc.queryForObject(
                "SELECT phone_number FROM user_profile WHERE user_account_id = ?", String.class, user);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

}
