package com.ddrissq.sigdosi.infrastructure.request.integration;

import com.ddrissq.sigdosi.infrastructure.request.support.RequestTestRecords;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import com.ddrissq.sigdosi.shared.support.TestAccounts;
import com.ddrissq.sigdosi.shared.support.TestApi;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@IntegrationTest
class RequestAuthorizationTest {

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
    @DisplayName(value = "Editar una solicitud y cambiar su estado son permisos independientes")
    void givenSeparatePermissions_whenUpdateRequest_thenEachOnlyAllowsItsChange() {
        // Given
        UUID request = RequestTestRecords.request(jdbc);
        String path = "/requests/" + request;
        String editor = api.bearer(userWith("REQUESTS_UPDATE"));
        String statusManager = api.bearer(userWith("REQUEST_STATUS_UPDATE"));
        // When + Then
        assertThat(api.patch(path, editor, Map.of("notes", "editado")).statusCode()).isEqualTo(200);
        assertThat(api.patch(path, editor, Map.of("status", "TO_DO")).statusCode()).isEqualTo(200);
        api.assertError(api.patch(path, editor, Map.of("status", "DONE")), 403, "ACCESS_DENIED");
        api.assertError(api.patch(path, statusManager, Map.of("notes", "no")), 403, "ACCESS_DENIED");
        api.assertError(api.patch(path, statusManager, Map.of("notes", "no", "status", "DONE")),
                403, "ACCESS_DENIED");
        assertThat(column("status", request)).isEqualTo("TO_DO");
        assertThat(api.patch(path, statusManager, Map.of("status", "IN_PROGRESS")).statusCode()).isEqualTo(200);
        assertThat(column("status", request)).isEqualTo("IN_PROGRESS");
        assertThat(column("notes", request)).isEqualTo("editado");
        api.assertError(api.patch(path, api.bearer(userWith("REQUESTS_READ")), Map.of("notes", "no")),
                403, "ACCESS_DENIED");
    }

    @Test
    @DisplayName(value = "Crear una solicitud con un estado avanzado exige además el permiso de estado")
    void givenCreatorWithoutStatusPermission_whenCreateDoneRequest_thenIsRejected() {
        // Given
        UUID healthFacility = RequestTestRecords.healthFacility(jdbc);
        String creator = api.bearer(userWith("REQUESTS_CREATE"));
        // When + Then
        assertThat(api.post("/requests", creator, newRequest(healthFacility, "TO_DO")).statusCode())
                .isEqualTo(201);
        api.assertError(api.post("/requests", creator, newRequest(healthFacility, "DONE")), 403, "ACCESS_DENIED");
    }

    @Test
    @DisplayName(value = "Los comentarios exigen permiso y además autoría")
    void givenComment_whenAccessedByOthers_thenRequiresPermissionAndOwnership() {
        // Given
        String base = "/requests/" + RequestTestRecords.request(jdbc) + "/comments";
        String[] permissions = {"REQUEST_COMMENTS_CREATE", "REQUEST_COMMENTS_UPDATE", "REQUEST_COMMENTS_DELETE"};
        String author = api.bearer(userWith(permissions));
        String other = api.bearer(userWith(permissions));
        String reader = api.bearer(userWith("REQUEST_COMMENTS_READ"));
        // When
        HttpResponse<String> created = api.post(base, author, Map.of("content", "propio"));
        // Then
        assertThat(created.statusCode()).isEqualTo(201);
        String comment = base + "/" + mapper.readTree(created.body()).get("id").asString();
        assertThat(mapper.readTree(created.body()).get("user").propertyNames())
                .contains("id", "firstName", "lastName")
                .isSubsetOf("id", "firstName", "lastName", "avatar");
        api.assertError(api.post(base, reader, Map.of("content", "no")), 403, "ACCESS_DENIED");
        assertThat(api.patch(comment, other, Map.of("content", "ajeno")).statusCode()).isEqualTo(400);
        assertThat(api.delete(comment, other).statusCode()).isEqualTo(400);
        assertThat(api.patch(comment, author, Map.of("content", "editado")).statusCode()).isEqualTo(200);
        assertThat(api.delete(comment, author).statusCode()).isBetween(200, 204);
    }

    private Map<String, Object> newRequest(UUID healthFacility, String status) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("healthFacility", healthFacility);
        body.put("requesterName", "Solicitante");
        body.put("requesterEmail", "solicitante@example.test");
        body.put("requesterPhoneNumber", "12345678");
        body.put("requesterOfficialPosition", "Cargo");
        body.put("requesterFunctionalPosition", "Puesto");
        body.put("roomsToExpand", 1);
        body.put("aproximateCost", 100);
        body.put("status", status);
        body.put("requestedDate", "2026-01-15");
        return body;
    }

    private UUID userWith(String... authorities) {
        return TestAccounts.user(jdbc, TestAccounts.role(jdbc, List.of(authorities)));
    }

    private String column(String column, UUID request) {
        return jdbc.queryForObject("SELECT " + column + " FROM request WHERE id = ?", String.class, request);
    }

}
