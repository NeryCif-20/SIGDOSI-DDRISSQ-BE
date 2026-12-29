package com.ddrissq.sigdosi.iam.security.integration;

import com.ddrissq.sigdosi.iam.permission.model.PermissionCatalog;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import com.ddrissq.sigdosi.shared.support.TestAccounts;
import com.ddrissq.sigdosi.shared.support.TestApi;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.InvocationTargetException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@IntegrationTest
class EndpointAuthorizationTest {

    private static final String AUTHENTICATED = "isAuthenticated()";

    private static final Set<String> PUBLIC_ENDPOINTS = Set.of(
            "POST /v1/auth/identify",
            "POST /v1/auth/login",
            "POST /v1/auth/password/forgot",
            "POST /v1/auth/refresh",
            "POST /v1/auth/password/token/validate",
            "POST /v1/auth/password/setup",
            "POST /v1/auth/logout",
            "GET /v1/files/{token}");

    private final JdbcTemplate jdbc;
    private final JwtEncoder jwtEncoder;
    private final ObjectMapper mapper;
    private final Environment environment;
    private final ApplicationContext context;
    @Qualifier("requestMappingHandlerMapping")
    private final RequestMappingHandlerMapping handlerMapping;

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
    @DisplayName(value = "El catálogo existe en la base de datos y el rol Admin lo tiene completo")
    void givenMigratedDatabase_whenReadPermissions_thenCatalogIsSeededForAdmin() {
        // When
        List<String> stored = jdbc.queryForList(
                "SELECT module || '_' || action FROM permission", String.class);
        List<String> admin = jdbc.queryForList("""
                SELECT p.module || '_' || p.action FROM role r
                JOIN role_permission rp ON rp.role_id = r.id
                JOIN permission p ON p.id = rp.permission_id
                WHERE r.name = 'Admin'
                """, String.class);
        // Then
        assertThat(stored).containsAll(PermissionCatalog.AUTHORITIES);
        assertThat(admin).containsExactlyInAnyOrderElementsOf(PermissionCatalog.AUTHORITIES);
    }

    @Test
    @DisplayName(value = "Todo endpoint no público declara exactamente la política esperada")
    void givenEndpoints_whenReadPolicies_thenTheyMatchTheExpectedOnes() {
        // Given
        Map<String, HandlerMethod> handlers = handlers();
        Map<String, Set<String>> declared = new LinkedHashMap<>();
        // When
        handlers.forEach((endpoint, handler) -> {
            PreAuthorize annotation = handler.getMethodAnnotation(PreAuthorize.class);
            if (PUBLIC_ENDPOINTS.contains(endpoint)) {
                assertThat(annotation).as(endpoint).isNull();
                return;
            }
            assertThat(annotation).as(endpoint).isNotNull();
            declared.put(endpoint, authorities(annotation.value()));
        });
        // Then
        assertThat(handlers).hasSize(88).containsKeys(PUBLIC_ENDPOINTS.toArray(String[]::new));
        assertThat(declared).containsExactlyInAnyOrderEntriesOf(expectedPolicies());
        Set<String> used = new TreeSet<>();
        declared.values().forEach(used::addAll);
        used.remove(AUTHENTICATED);
        assertThat(used).containsExactlyInAnyOrderElementsOf(PermissionCatalog.AUTHORITIES);
    }

    @Test
    @DisplayName(value = "Cada endpoint protegido rechaza a quien no tiene su permiso y admite a quien lo tiene")
    void givenProtectedEndpoints_whenInvoke_thenEnforcesTheirPolicy() {
        // Given
        Map<String, HandlerMethod> handlers = handlers();
        // When + Then
        expectedPolicies().forEach((endpoint, allowed) -> {
            if (endpoint.equals("POST /v1/files")) {
                return;
            }
            HandlerMethod handler = handlers.get(endpoint);
            Authentication anonymous = new AnonymousAuthenticationToken(
                    "key", "anonymous", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
            assertThat(isDenied(handler, anonymous)).as("anónimo %s", endpoint).isTrue();
            if (allowed.contains(AUTHENTICATED)) {
                assertThat(isDenied(handler, authenticated(Set.of()))).as("sin permisos %s", endpoint).isFalse();
                return;
            }
            Set<String> others = new HashSet<>(PermissionCatalog.AUTHORITIES);
            others.removeAll(allowed);
            assertThat(isDenied(handler, authenticated(Set.of()))).as("sin permisos %s", endpoint).isTrue();
            assertThat(isDenied(handler, authenticated(others))).as("otros permisos %s", endpoint).isTrue();
            allowed.forEach(authority -> assertThat(isDenied(handler, authenticated(Set.of(authority))))
                    .as("%s con %s", endpoint, authority)
                    .isFalse());
        });
    }

    @Test
    @DisplayName(value = "Lectura, escritura y dependencias de selectores son independientes")
    void givenSelectorPermissions_whenRequest_thenReadAndWriteStayIndependent() {
        // Given
        String reader = api.bearer(userWith("DMS_READ"));
        String rissCreator = api.bearer(userWith("RISS_CREATE"));
        Map<String, Object> dms = Map.of("name", "DMS " + ThreadLocalRandom.current().nextLong(1_000_000_000L));
        // When + Then
        api.assertError(api.post("/dms", reader, dms), 403, "ACCESS_DENIED");
        assertThat(api.post("/dms", api.bearer(userWith("DMS_CREATE")), dms).statusCode()).isEqualTo(201);
        assertThat(api.get("/dms", rissCreator).statusCode()).isEqualTo(200);
        api.assertError(api.get("/dms/" + UUID.randomUUID(), rissCreator), 403, "ACCESS_DENIED");
        assertThat(api.get("/dms/" + UUID.randomUUID(), reader).statusCode()).isEqualTo(404);
    }

    @Test
    @DisplayName(value = "Las operaciones propias no requieren permisos administrativos")
    void givenUserWithoutPermissions_whenUseOwnEndpoints_thenIsAllowed() {
        // Given
        UUID user = userWith();
        String token = api.bearer(user);
        // When + Then
        assertThat(api.get("/users/me", token).statusCode()).isEqualTo(200);
        assertThat(api.patch("/users/me", token, Map.of("lastName", "Propio")).statusCode()).isEqualTo(200);
        api.assertError(api.get("/users", token), 403, "ACCESS_DENIED");
        api.assertError(api.get("/users/" + user, token), 403, "ACCESS_DENIED");
    }

    @Test
    @DisplayName(value = "El catálogo de permisos es de solo lectura")
    void givenAdmin_whenWritePermissions_thenMethodIsNotAllowed() {
        // Given
        String admin = api.bearer(TestAccounts.admin(jdbc));
        UUID permission = jdbc.queryForObject(
                "SELECT id FROM permission WHERE module = 'DMS' AND action = 'READ'", UUID.class);
        String path = "/permissions/" + permission;
        // When + Then
        assertThat(api.get(path, admin).statusCode()).isEqualTo(200);
        assertThat(api.post("/permissions", admin, Map.of("module", "OTHER", "action", "READ")).statusCode())
                .isEqualTo(405);
        assertThat(api.patch(path, admin, Map.of("module", "OTHER")).statusCode()).isEqualTo(405);
        assertThat(api.delete(path, admin).statusCode()).isEqualTo(405);
        assertThat(api.get(path, admin).statusCode()).isEqualTo(200);
    }

    private Map<String, HandlerMethod> handlers() {
        Map<String, HandlerMethod> handlers = new LinkedHashMap<>();
        handlerMapping.getHandlerMethods().forEach((info, handler) -> {
            if (!handler.getBeanType().getPackageName().startsWith("com.ddrissq.sigdosi")
                    || handler.getBeanType().getEnclosingClass() != null) {
                return;
            }
            info.getMethodsCondition().getMethods().forEach(method ->
                    info.getPathPatternsCondition().getPatternValues().forEach(pattern ->
                            handlers.put(method.name() + " " + pattern, handler)));
        });
        return handlers;
    }

    private Set<String> authorities(String expression) {
        if (expression.equals(AUTHENTICATED)) {
            return Set.of(AUTHENTICATED);
        }
        if (expression.startsWith("@fileAccessPolicy")) {
            return Set.of();
        }
        return Pattern.compile("'([A-Z_]+)'")
                .matcher(expression)
                .results()
                .map((MatchResult match) -> match.group(1))
                .collect(Collectors.toSet());
    }

    private Authentication authenticated(Set<String> authorities) {
        return new TestingAuthenticationToken(
                "usuario", "n/a", AuthorityUtils.createAuthorityList(authorities.toArray(String[]::new)));
    }

    private boolean isDenied(HandlerMethod handler, Authentication authentication) {
        Object bean = context.getBean(handler.getBeanType());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        try {
            handler.getMethod().invoke(bean, new Object[handler.getMethod().getParameterCount()]);
            return false;
        } catch (InvocationTargetException ex) {
            return ex.getCause() instanceof AuthorizationDeniedException;
        } catch (IllegalAccessException ex) {
            throw new AssertionError(ex);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private UUID userWith(String... authorities) {
        return TestAccounts.user(jdbc, TestAccounts.role(jdbc, List.of(authorities)));
    }

    private static Map<String, Set<String>> expectedPolicies() {
        Map<String, Set<String>> policies = new LinkedHashMap<>();
        Policies p = (endpoint, authorities) -> policies.put(endpoint, Set.of(authorities));

        p.add("POST /v1/files");
        p.add("GET /v1/users/me", AUTHENTICATED);
        p.add("PATCH /v1/users/me", AUTHENTICATED);
        p.add("PATCH /v1/users/me/avatar", AUTHENTICATED);
        p.add("DELETE /v1/users/me/avatar", AUTHENTICATED);
        p.add("PATCH /v1/users/me/password", AUTHENTICATED);

        p.add("GET /v1/users", "USERS_READ");
        p.add("GET /v1/users/{id}", "USERS_READ");
        p.add("POST /v1/users", "USERS_CREATE");
        p.add("PATCH /v1/users/{id}", "USERS_UPDATE", "USER_STATUS_UPDATE");

        p.add("GET /v1/roles", "ROLES_READ", "USERS_READ", "USERS_CREATE", "USERS_UPDATE");
        p.add("GET /v1/roles/{id}", "ROLES_READ");
        p.add("POST /v1/roles", "ROLES_CREATE");
        p.add("PATCH /v1/roles/{id}", "ROLES_UPDATE");
        p.add("DELETE /v1/roles/{id}", "ROLES_DELETE");

        p.add("GET /v1/permissions", "PERMISSIONS_READ", "ROLES_READ", "ROLES_CREATE", "ROLES_UPDATE");
        p.add("GET /v1/permissions/{id}", "PERMISSIONS_READ");

        p.add("GET /v1/dms", "DMS_READ", "RISS_READ", "RISS_CREATE", "RISS_UPDATE",
                "COMMUNITIES_READ", "HEALTH_FACILITIES_READ", "REQUESTS_READ");
        p.add("GET /v1/dms/{id}", "DMS_READ");
        p.add("POST /v1/dms", "DMS_CREATE");
        p.add("PATCH /v1/dms/{id}", "DMS_UPDATE");

        p.add("GET /v1/riss", "RISS_READ", "COMMUNITIES_READ", "COMMUNITIES_CREATE",
                "COMMUNITIES_UPDATE", "HEALTH_FACILITIES_READ", "REQUESTS_READ");
        p.add("GET /v1/riss/{id}", "RISS_READ");
        p.add("POST /v1/riss", "RISS_CREATE");
        p.add("PATCH /v1/riss/{id}", "RISS_UPDATE");

        p.add("GET /v1/communities", "COMMUNITIES_READ", "HEALTH_FACILITIES_READ",
                "HEALTH_FACILITIES_CREATE", "HEALTH_FACILITIES_UPDATE", "REQUESTS_READ");
        p.add("GET /v1/communities/filters", "COMMUNITIES_READ");
        p.add("GET /v1/communities/{id}", "COMMUNITIES_READ");
        p.add("POST /v1/communities", "COMMUNITIES_CREATE");
        p.add("PATCH /v1/communities/{id}", "COMMUNITIES_UPDATE");

        p.add("GET /v1/health-facility-types", "FACILITY_TYPES_READ", "HEALTH_FACILITIES_READ",
                "HEALTH_FACILITIES_CREATE", "HEALTH_FACILITIES_UPDATE");
        p.add("GET /v1/health-facility-types/{id}", "FACILITY_TYPES_READ");
        p.add("POST /v1/health-facility-types", "FACILITY_TYPES_CREATE");
        p.add("PATCH /v1/health-facility-types/{id}", "FACILITY_TYPES_UPDATE");

        p.add("GET /v1/health-facilities", "HEALTH_FACILITIES_READ", "REQUESTS_READ",
                "REQUESTS_CREATE");
        p.add("GET /v1/health-facilities/filters", "HEALTH_FACILITIES_READ");
        p.add("GET /v1/health-facilities/{id}", "HEALTH_FACILITIES_READ");
        p.add("POST /v1/health-facilities", "HEALTH_FACILITIES_CREATE");
        p.add("PATCH /v1/health-facilities/{id}", "HEALTH_FACILITIES_UPDATE");

        String images = "/v1/health-facilities/{healthFacilityId}/images";
        p.add("GET " + images, "HEALTH_FACILITIES_READ");
        p.add("POST " + images, "FACILITY_IMAGES_CREATE");
        p.add("DELETE " + images + "/{id}", "FACILITY_IMAGES_DELETE");

        p.add("GET /v1/building-elements", "BUILDING_ELEMENTS_READ", "FACILITY_ELEMENTS_CREATE",
                "FACILITY_ELEMENTS_UPDATE", "REQUEST_ELEMENTS_CREATE", "REQUEST_ELEMENTS_UPDATE");
        p.add("GET /v1/building-elements/{id}", "BUILDING_ELEMENTS_READ");
        p.add("POST /v1/building-elements", "BUILDING_ELEMENTS_CREATE");
        p.add("PATCH /v1/building-elements/{id}", "BUILDING_ELEMENTS_UPDATE");

        p.add("GET /v1/building-materials", "BUILDING_MATERIALS_READ", "FACILITY_ELEMENTS_READ",
                "FACILITY_ELEMENTS_CREATE", "FACILITY_ELEMENTS_UPDATE",
                "REQUEST_ELEMENTS_CREATE", "REQUEST_ELEMENTS_UPDATE");
        p.add("GET /v1/building-materials/{id}", "BUILDING_MATERIALS_READ");
        p.add("POST /v1/building-materials", "BUILDING_MATERIALS_CREATE");
        p.add("PATCH /v1/building-materials/{id}", "BUILDING_MATERIALS_UPDATE");

        p.add("GET /v1/plan-types", "PLAN_TYPES_READ", "PLANS_READ", "PLANS_CREATE", "PLANS_UPDATE");
        p.add("GET /v1/plan-types/{id}", "PLAN_TYPES_READ");
        p.add("POST /v1/plan-types", "PLAN_TYPES_CREATE");
        p.add("PATCH /v1/plan-types/{id}", "PLAN_TYPES_UPDATE");

        String elements = "/v1/health-facilities/{healthFacilityId}/facility-elements";
        p.add("GET " + elements, "FACILITY_ELEMENTS_READ");
        p.add("POST " + elements, "FACILITY_ELEMENTS_CREATE");
        p.add("PATCH " + elements + "/{id}", "FACILITY_ELEMENTS_UPDATE");
        p.add("DELETE " + elements + "/{id}", "FACILITY_ELEMENTS_DELETE");

        String plans = "/v1/health-facilities/{healthFacilityId}/plans";
        p.add("GET " + plans, "PLANS_READ");
        p.add("POST " + plans, "PLANS_CREATE");
        p.add("PATCH " + plans + "/{id}", "PLANS_UPDATE");
        p.add("DELETE " + plans + "/{id}", "PLANS_DELETE");

        p.add("GET /v1/requests", "REQUESTS_READ");
        p.add("GET /v1/requests/filters", "REQUESTS_READ");
        p.add("GET /v1/requests/{id}", "REQUESTS_READ");
        p.add("POST /v1/requests", "REQUESTS_CREATE");
        p.add("PATCH /v1/requests/{id}", "REQUESTS_UPDATE", "REQUEST_STATUS_UPDATE");
        p.add("DELETE /v1/requests/{id}", "REQUESTS_DELETE");

        String requestElements = "/v1/requests/{requestId}/elements";
        p.add("GET " + requestElements, "REQUEST_ELEMENTS_READ");
        p.add("GET " + requestElements + "/{id}", "REQUEST_ELEMENTS_READ");
        p.add("POST " + requestElements, "REQUEST_ELEMENTS_CREATE");
        p.add("PATCH " + requestElements + "/{id}", "REQUEST_ELEMENTS_UPDATE");
        p.add("DELETE " + requestElements + "/{id}", "REQUEST_ELEMENTS_DELETE");

        String attachments = "/v1/requests/{requestId}/attachments";
        p.add("GET " + attachments, "REQUEST_ATTACHMENTS_READ");
        p.add("POST " + attachments, "REQUEST_ATTACHMENTS_CREATE");
        p.add("POST " + attachments + "/remove", "REQUEST_ATTACHMENTS_DELETE");

        String comments = "/v1/requests/{requestId}/comments";
        p.add("GET " + comments, "REQUEST_COMMENTS_READ");
        p.add("POST " + comments, "REQUEST_COMMENTS_CREATE");
        p.add("PATCH " + comments + "/{id}", "REQUEST_COMMENTS_UPDATE");
        p.add("DELETE " + comments + "/{id}", "REQUEST_COMMENTS_DELETE");
        return policies;
    }

    @FunctionalInterface
    private interface Policies {
        void add(String endpoint, String... authorities);
    }

}
