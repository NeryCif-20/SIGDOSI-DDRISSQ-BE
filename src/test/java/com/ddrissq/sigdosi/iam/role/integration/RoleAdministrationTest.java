package com.ddrissq.sigdosi.iam.role.integration;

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
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.ddrissq.sigdosi.shared.support.TestLocks.ADMINISTRATION_LOCK;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@IntegrationTest
class RoleAdministrationTest {

    private static final List<String> DELEGATOR_PERMISSIONS = List.of(
            "ROLES_READ", "ROLES_CREATE", "ROLES_UPDATE", "ROLES_DELETE",
            "USERS_READ", "USERS_CREATE", "USERS_UPDATE", "USER_STATUS_UPDATE");

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager transactionManager;

    private TestApi api;
    private TestLocks locks;

    private enum Operation {
        CREATE_ROLE("ROLES_CREATE"),
        UPDATE_ROLE("ROLES_UPDATE"),
        DELETE_ROLE("ROLES_DELETE");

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
    @DisplayName(value = "Nadie puede otorgar ni tocar permisos que no posee")
    void givenDelegator_whenExceedOwnPermissions_thenIsRejected() {
        // Given
        UUID delegatorRole = TestAccounts.role(jdbc, DELEGATOR_PERMISSIONS);
        String token = api.bearer(TestAccounts.user(jdbc, delegatorRole));
        UUID adminRole = jdbc.queryForObject("SELECT id FROM role WHERE name = 'Admin'", UUID.class);
        UUID lowRole = TestAccounts.role(jdbc, List.of());
        int adminPermissions = permissionCount(adminRole);
        // When + Then
        api.assertError(api.post("/roles", token, newRole(List.of(permission("DMS_CREATE")))),
                403, "PRIVILEGE_EXCEEDED");
        assertThat(api.post("/roles", token, newRole(List.of(permission("USERS_READ")))).statusCode())
                .isEqualTo(201);
        api.assertError(patch(delegatorRole, token, Map.of("description", "propio")),
                403, "SELF_MODIFICATION_FORBIDDEN");
        api.assertError(patch(adminRole, token, Map.of("description", "ajeno")), 403, "PRIVILEGE_EXCEEDED");
        api.assertError(api.delete("/roles/" + adminRole, token), 403, "PRIVILEGE_EXCEEDED");
        api.assertError(patch(lowRole, token, Map.of("permissions", List.of(permission("DMS_READ")))),
                403, "PRIVILEGE_EXCEEDED");
        assertThat(permissionCount(lowRole)).isZero();
        assertThat(permissionCount(adminRole)).isEqualTo(adminPermissions);
    }

    @Test
    @DisplayName(value = "No se pueden cambiar los permisos de un rol equivalente que tiene usuarios")
    void givenPeerRole_whenChangePermissions_thenIsRejected() {
        // Given
        String token = api.bearer(userWith(DELEGATOR_PERMISSIONS.toArray(String[]::new)));
        UUID peerRole = TestAccounts.role(jdbc, DELEGATOR_PERMISSIONS);
        TestAccounts.user(jdbc, peerRole);
        // When + Then
        api.assertError(patch(peerRole, token, Map.of("permissions", List.of(permission("USERS_READ")))),
                403, "PEER_MODIFICATION_FORBIDDEN");
        api.assertError(patch(peerRole, token, Map.of("permissions", List.of())),
                403, "PEER_MODIFICATION_FORBIDDEN");
        assertThat(permissionCount(peerRole)).isEqualTo(DELEGATOR_PERMISSIONS.size());
        assertThat(patch(peerRole, token, Map.of(
                "description", "par",
                "permissions", DELEGATOR_PERMISSIONS.stream().map(this::permission).toList())).statusCode())
                .isEqualTo(200);
    }

    @Test
    @DisplayName(value = "Los roles subordinados, vacíos o sin usuarios se siguen administrando")
    void givenManageableRoles_whenAdministered_thenIsAllowedUntilTheyBecomePeers() {
        // Given
        String token = api.bearer(userWith(DELEGATOR_PERMISSIONS.toArray(String[]::new)));
        UUID lowRole = TestAccounts.role(jdbc, List.of("USERS_READ", "USERS_UPDATE"));
        TestAccounts.user(jdbc, lowRole);
        UUID emptyRole = TestAccounts.role(jdbc, List.of());
        TestAccounts.user(jdbc, emptyRole);
        UUID unused = TestAccounts.role(jdbc, DELEGATOR_PERMISSIONS);
        List<UUID> all = DELEGATOR_PERMISSIONS.stream().map(this::permission).toList();
        // When + Then
        assertThat(patch(lowRole, token, Map.of("permissions", List.of(permission("USERS_READ")))).statusCode())
                .isEqualTo(200);
        assertThat(patch(emptyRole, token, Map.of("description", "vacío")).statusCode()).isEqualTo(200);
        assertThat(patch(unused, token, Map.of("permissions", List.of())).statusCode()).isEqualTo(200);
        assertThat(patch(unused, token, Map.of("permissions", all)).statusCode()).isEqualTo(200);
        assertThat(api.delete("/roles/" + unused, token).statusCode()).isEqualTo(204);
        assertThat(patch(emptyRole, token, Map.of("permissions", all)).statusCode()).isEqualTo(200);
        api.assertError(patch(emptyRole, token, Map.of("permissions", List.of())),
                403, "PEER_MODIFICATION_FORBIDDEN");
    }

    @Test
    @DisplayName(value = "Los permisos de un rol se conservan si se omiten y se quitan con una lista vacía")
    void givenRole_whenPermissionsOmittedOrEmpty_thenKeepsOrClearsThem() {
        // Given
        String admin = api.bearer(TestAccounts.admin(jdbc));
        UUID role = TestAccounts.role(jdbc, List.of("DMS_READ", "RISS_READ"));
        Map<String, Object> omitted = new LinkedHashMap<>();
        omitted.put("description", "sin cambios de permisos");
        omitted.put("permissions", null);
        // When + Then
        assertThat(patch(role, admin, omitted).statusCode()).isEqualTo(200);
        assertThat(permissionCount(role)).isEqualTo(2);
        assertThat(patch(role, admin, Map.of("permissions", List.of(permission("DMS_READ")))).statusCode())
                .isEqualTo(200);
        assertThat(permissionCount(role)).isEqualTo(1);
        assertThat(patch(role, admin, Map.of("permissions", List.of())).statusCode()).isEqualTo(200);
        assertThat(permissionCount(role)).isZero();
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
    @DisplayName(value = "Un rol equivalente que recibe usuarios mientras se espera el bloqueo queda protegido")
    void givenWaitingUpdate_whenEquivalentRoleGetsUsers_thenIsRejected() {
        // Given
        String token = api.bearer(userWith("ROLES_UPDATE"));
        UUID role = TestAccounts.role(jdbc, List.of("ROLES_UPDATE"));
        UUID target = userWith();
        // When
        List<Integer> statuses = whileAdministrationLocked(
                () -> jdbc.update("UPDATE user_account SET role_id = ? WHERE id = ?", role, target),
                List.of(() -> send("PATCH", "/roles/" + role, token, Map.of("permissions", List.of()))));
        // Then
        assertThat(statuses).containsExactly(403);
        assertThat(permissionCount(role)).isEqualTo(1);
    }

    private void assertRejectedAfter(Operation operation, Consumer<UUID> change) {
        // Given
        UUID actor = userWith(operation.authority);
        UUID role = TestAccounts.role(jdbc, List.of());
        String token = api.bearer(actor);
        String method = switch (operation) {
            case CREATE_ROLE -> "POST";
            case UPDATE_ROLE -> "PATCH";
            case DELETE_ROLE -> "DELETE";
        };
        String path = operation == Operation.CREATE_ROLE ? "/roles" : "/roles/" + role;
        Map<String, Object> body = switch (operation) {
            case CREATE_ROLE -> newRole(List.of());
            case UPDATE_ROLE -> Map.of("description", "cambiada");
            case DELETE_ROLE -> null;
        };
        int roles = jdbc.queryForObject("SELECT count(*) FROM role", Integer.class);
        // When
        List<Integer> statuses = whileAdministrationLocked(() -> change.accept(actor),
                List.of(() -> send(method, path, token, body)));
        // Then
        assertThat(statuses).containsExactly(403);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM role", Integer.class)).isEqualTo(roles);
        assertThat(jdbc.queryForObject("SELECT description FROM role WHERE id = ?", String.class, role)).isNull();
    }

    private List<Integer> whileAdministrationLocked(
            Runnable change,
            List<Supplier<CompletableFuture<Integer>>> requests) {
        return locks.whileLocked(() -> jdbc.queryForList(ADMINISTRATION_LOCK), change, requests);
    }

    private CompletableFuture<Integer> send(String method, String path, String token, Map<String, Object> body) {
        return api.sendAsync(method, path, token, body).thenApply(HttpResponse::statusCode);
    }

    private HttpResponse<String> patch(UUID role, String token, Map<String, Object> body) {
        return api.patch("/roles/" + role, token, body);
    }

    private Map<String, Object> newRole(List<UUID> permissions) {
        return Map.of("name", "rol " + UUID.randomUUID().toString().substring(0, 20), "permissions", permissions);
    }

    private UUID userWith(String... authorities) {
        return TestAccounts.user(jdbc, TestAccounts.role(jdbc, List.of(authorities)));
    }

    private UUID permission(String authority) {
        return jdbc.queryForObject(
                "SELECT id FROM permission WHERE module || '_' || action = ?", UUID.class, authority);
    }

    private int permissionCount(UUID role) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM role_permission WHERE role_id = ?", Integer.class, role);
    }

}
