package com.ddrissq.sigdosi.iam.auth.support;

import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.auth.mail.model.PasswordSetupMailData;
import com.ddrissq.sigdosi.iam.auth.mail.service.AuthMailService;
import com.ddrissq.sigdosi.shared.support.TestAccounts;
import com.ddrissq.sigdosi.shared.support.TestApi;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;

/**
 * Drives the authentication endpoints against persisted accounts.
 */
public record AuthFlows(
        TestApi api,
        JdbcTemplate jdbc,
        PasswordEncoder passwordEncoder,
        HashService hashService,
        AuthMailService mailService) {

    public static final String REFRESH = "refresh-token";
    public static final String FLOW = "flow-token";

    public record Account(UUID id, String email) {
    }

    public record Response(int status, JsonNode body, List<String> cookies) {

        public String setCookie(String name) {
            return cookies.stream().filter(value -> value.startsWith(name + "=")).findFirst().orElse(null);
        }

        public String cookie(String name) {
            String header = setCookie(name);
            return header == null ? null : header.substring(name.length() + 1, header.indexOf(';'));
        }

    }

    public Account account(String status) {
        UUID user = TestAccounts.user(jdbc, TestAccounts.role(jdbc, List.of()));
        jdbc.update("UPDATE user_account SET password_hash = ?, status = ? WHERE id = ?",
                passwordEncoder.encode(PASSWORD), status, user);
        String email = jdbc.queryForObject("SELECT email FROM user_account WHERE id = ?", String.class, user);
        return new Account(user, email);
    }

    public CompletableFuture<Response> post(
            String path,
            String cookieName,
            String cookie,
            Map<String, String> body) {
        HttpRequest.Builder builder = api.request(path);
        if (cookie != null) {
            builder.header("Cookie", cookieName + "=" + cookie);
        }
        if (body == null) {
            builder.POST(HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(api.mapper().writeValueAsString(body)));
        }
        return api.send(builder.build())
                .thenApply(this::response);
    }

    public CompletableFuture<Response> identifyAsync(Account account) {
        return post("/auth/identify", null, null, Map.of("email", account.email()));
    }

    public Response identify(Account account) {
        return identifyAsync(account).join();
    }

    public CompletableFuture<Response> updateUserAsync(UUID actor, Account account, Map<String, Object> body) {
        return api.sendAsync("PATCH", "/users/" + account.id(), api.bearer(actor), body)
                .thenApply(this::response);
    }

    public Response updateUser(UUID actor, Account account, Map<String, Object> body) {
        return updateUserAsync(actor, account, body).join();
    }

    public Response updateProfile(Account account, Map<String, Object> body) {
        return api.sendAsync("PATCH", "/users/me", api.bearer(account.id()), body)
                .thenApply(this::response)
                .join();
    }

    public CompletableFuture<Response> loginAsync(String flow) {
        return post("/auth/login", FLOW, flow, Map.of("password", PASSWORD));
    }

    public Response passwordLogin(String flow, String password) {
        return post("/auth/login", FLOW, flow, Map.of("password", password)).join();
    }

    public String login(Account account) {
        Response response = passwordLogin(identify(account).cookie(FLOW), PASSWORD);
        assertThat(response.status()).isEqualTo(200);
        return response.cookie(REFRESH);
    }

    public CompletableFuture<Response> refreshAsync(String token) {
        return post("/auth/refresh", REFRESH, token, null);
    }

    public Response refresh(String token) {
        return refreshAsync(token).join();
    }

    public CompletableFuture<Response> logoutAsync(String token) {
        return post("/auth/logout", REFRESH, token, null);
    }

    public CompletableFuture<Response> forgotPasswordAsync(String flow) {
        return post("/auth/password/forgot", FLOW, flow, null);
    }

    public CompletableFuture<Response> setupPasswordAsync(String token) {
        return post("/auth/password/setup", null, null,
                Map.of("token", token, "newPassword", PASSWORD, "confirmNewPassword", PASSWORD));
    }

    public Response setupPassword(String token) {
        return setupPasswordAsync(token).join();
    }

    public String requestPasswordReset(Account account) {
        clearInvocations(mailService);
        assertThat(forgotPasswordAsync(identify(account).cookie(FLOW)).join().status()).isEqualTo(204);
        return lastMailedToken();
    }

    public String lastMailedToken() {
        ArgumentCaptor<PasswordSetupMailData> mail = ArgumentCaptor.forClass(PasswordSetupMailData.class);
        verify(mailService).sendPasswordSetupMail(mail.capture());
        return mail.getValue().token();
    }

    public String status(Account account) {
        return jdbc.queryForObject("SELECT status FROM user_account WHERE id = ?", String.class, account.id());
    }

    public String passwordHash(Account account) {
        return jdbc.queryForObject("SELECT password_hash FROM user_account WHERE id = ?", String.class, account.id());
    }

    public int activeSessions(Account account) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM refresh_token WHERE user_account_id = ? AND revoked_at IS NULL",
                Integer.class, account.id());
    }

    public UUID familyOf(String token) {
        return jdbc.queryForObject("SELECT family_id FROM refresh_token WHERE token_hash = ?", UUID.class, hash(token));
    }

    public boolean exists(String token) {
        return jdbc.queryForObject(
                "SELECT count(*) > 0 FROM refresh_token WHERE token_hash = ?", Boolean.class, hash(token));
    }

    public boolean isRevoked(String token) {
        return jdbc.queryForObject(
                "SELECT revoked_at IS NOT NULL FROM refresh_token WHERE token_hash = ?", Boolean.class, hash(token));
    }

    public void expire(String token) {
        jdbc.update("UPDATE refresh_token SET expires_at = now() - interval '1 minute' WHERE token_hash = ?",
                hash(token));
    }

    public int tokensInFamily(String token) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM refresh_token WHERE family_id = ?", Integer.class, familyOf(token));
    }

    public int activeTokens(String token) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM refresh_token WHERE family_id = ? AND revoked_at IS NULL",
                Integer.class, familyOf(token));
    }

    public void assertError(Response response, int status, String code) {
        assertThat(response.status()).isEqualTo(status);
        assertThat(response.body()).isNotNull();
        assertThat(response.body().get("code").asString()).isEqualTo(code);
    }

    private Response response(HttpResponse<String> response) {
        return new Response(
                response.statusCode(),
                response.body().isBlank() ? null : api.mapper().readTree(response.body()),
                response.headers().allValues("set-cookie"));
    }

    private String hash(String token) {
        return hashService.digestHex(token, "SHA-256");
    }

}
