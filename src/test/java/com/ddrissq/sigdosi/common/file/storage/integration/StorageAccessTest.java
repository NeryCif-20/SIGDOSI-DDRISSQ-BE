package com.ddrissq.sigdosi.common.file.storage.integration;

import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.storage.dto.FileAccessRequest;
import com.ddrissq.sigdosi.common.file.storage.model.FileDisposition;
import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import com.ddrissq.sigdosi.shared.support.TestAccounts;
import com.ddrissq.sigdosi.shared.support.TestApi;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RequiredArgsConstructor
@IntegrationTest
class StorageAccessTest {

    @TempDir
    private static Path storage;

    private final Environment environment;
    private final ObjectMapper mapper;
    private final JwtEncoder jwtEncoder;
    private final JdbcTemplate jdbc;
    private final StorageService storageService;

    private TestApi api;

    @DynamicPropertySource
    static void storagePath(DynamicPropertyRegistry registry) {
        registry.add("app.files.storage.local.path", () -> storage.resolve("files").toString());
    }

    @BeforeEach
    void setUp() {
        api = new TestApi(environment, mapper, jwtEncoder);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        api.close();
    }

    @Test
    @DisplayName(value = "El acceso a archivos exige el permiso del recurso y no sale del almacenamiento")
    void givenStoredFiles_whenAccess_thenFollowsTheParentResourcePermissions() throws IOException {
        // Given
        UUID owner = userWith();
        UUID healthFacility = UUID.randomUUID();
        String avatar = store("USERS/" + owner + "/avatar.txt");
        String image = store("HEALTH_FACILITIES/" + healthFacility + "/imagen.txt");
        String plan = store("HEALTH_FACILITIES/" + healthFacility + "/PLANS/" + UUID.randomUUID() + "/plano.txt");
        String attachment = store(
                "HEALTH_FACILITIES/" + healthFacility + "/REQUESTS/" + UUID.randomUUID() + "/adjunto.txt");
        Files.writeString(storage.resolve("secreto.txt"), "secreto");
        String nobody = api.bearer(userWith());
        // When + Then
        assertThat(access(api.bearer(owner), avatar)).isEqualTo(200);
        assertThat(access(nobody, avatar)).isEqualTo(403);
        assertThat(access(api.bearer(userWith("USERS_READ")), avatar)).isEqualTo(200);
        assertThat(access(api.bearer(userWith("REQUEST_COMMENTS_READ")), avatar)).isEqualTo(200);
        assertThat(access(nobody, image)).isEqualTo(403);
        assertThat(access(api.bearer(userWith("HEALTH_FACILITIES_READ")), image)).isEqualTo(200);
        assertThat(access(api.bearer(userWith("HEALTH_FACILITIES_READ")), plan)).isEqualTo(403);
        assertThat(access(api.bearer(userWith("PLANS_READ")), plan)).isEqualTo(200);
        assertThat(access(api.bearer(userWith("PLANS_READ")), attachment)).isEqualTo(403);
        assertThat(access(api.bearer(userWith("REQUEST_ATTACHMENTS_READ")), attachment)).isEqualTo(200);
        assertThat(access(api.bearer(TestAccounts.admin(jdbc)), "USERS/" + owner + "/../../../secreto.txt"))
                .isEqualTo(403);
        assertThat(access(null, avatar)).isEqualTo(401);
        assertThatThrownBy(() -> storageService.access(
                new FileAccessRequest("../secreto.txt"), FileDisposition.INLINE))
                .isInstanceOf(ResourceNotFoundException.class);

        HttpResponse<String> granted = api.post("/files", api.bearer(owner), Map.of("path", avatar));
        String url = mapper.readTree(granted.body()).get("url").asString();
        assertThat(api.get("/files/" + url, null).statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName(value = "Solo se firman enlaces de archivos regulares dentro del almacenamiento")
    void givenDirectoriesAndLinks_whenAccess_thenOnlyServesRegularFilesInside()
            throws IOException, InterruptedException {
        // Given
        String base = "HEALTH_FACILITIES/" + UUID.randomUUID();
        store(base + "/PLANS/" + UUID.randomUUID() + "/plano.txt");
        String reader = api.bearer(userWith("HEALTH_FACILITIES_READ"));
        Path outside = Files.createTempDirectory(storage, "fuera");
        Files.writeString(outside.resolve("secreto.txt"), "secreto");
        UUID linked = UUID.randomUUID();
        link(storage.resolve("files").resolve("HEALTH_FACILITIES/" + linked), outside);
        // When + Then
        assertThat(access(reader, base + "/PLANS")).isEqualTo(404);
        assertThat(access(reader, base + "/inexistente.txt")).isEqualTo(404);
        assertThat(access(reader, "HEALTH_FACILITIES/" + linked + "/secreto.txt")).isEqualTo(404);
    }

    private void link(Path link, Path target) throws IOException, InterruptedException {
        try {
            Files.createSymbolicLink(link, target);
        } catch (IOException | UnsupportedOperationException ex) {
            // Windows only allows symbolic links to privileged users; a junction needs no privileges.
            Process process = new ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), target.toString())
                    .start();
            try {
                assertThat(process.waitFor(10, TimeUnit.SECONDS)).isTrue();
                assertThat(process.exitValue()).isZero();
            } finally {
                process.destroyForcibly();
            }
        }
    }

    private String store(String relative) throws IOException {
        Path file = storage.resolve("files").resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "contenido");
        return relative;
    }

    private int access(String token, String path) {
        return api.post("/files", token, Map.of("path", path)).statusCode();
    }

    private UUID userWith(String... authorities) {
        return TestAccounts.user(jdbc, TestAccounts.role(jdbc, List.of(authorities)));
    }

}
