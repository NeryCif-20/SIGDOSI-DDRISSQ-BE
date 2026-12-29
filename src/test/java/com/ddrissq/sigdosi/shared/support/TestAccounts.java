package com.ddrissq.sigdosi.shared.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class TestAccounts {

    public static UUID role(JdbcTemplate jdbc, Collection<String> authorities) {
        UUID role = jdbc.queryForObject(
                "INSERT INTO role (name, created_at, updated_at) VALUES (?, now(), now()) RETURNING id",
                UUID.class, "rol-" + suffix());
        authorities.forEach(authority -> grant(jdbc, role, authority));
        return role;
    }

    public static void grant(JdbcTemplate jdbc, UUID role, String authority) {
        int granted = jdbc.update("""
                INSERT INTO role_permission (role_id, permission_id)
                SELECT ?, id FROM permission WHERE module || '_' || action = ?
                """, role, authority);
        if (granted != 1) {
            throw new IllegalArgumentException("Unknown authority " + authority);
        }
    }

    public static UUID user(JdbcTemplate jdbc, UUID role) {
        String suffix = suffix();
        UUID user = jdbc.queryForObject("""
                INSERT INTO user_account (role_id, email, password_hash, status, created_at, updated_at)
                VALUES (?, ?, 'sin-acceso', 'ACTIVE', now(), now()) RETURNING id
                """, UUID.class, role, "actor-" + suffix + "@example.test");
        jdbc.update("""
                INSERT INTO user_profile (user_account_id, cui, first_name, last_name, created_at, updated_at)
                VALUES (?, ?, 'Prueba', 'Autorización', now(), now())
                """, user, suffix);
        return user;
    }

    public static UUID admin(JdbcTemplate jdbc) {
        UUID role = jdbc.queryForObject("SELECT id FROM role WHERE name = 'Admin'", UUID.class);
        return user(jdbc, role);
    }

    public static <T> T actingAs(UUID user, Supplier<T> action) {
        Jwt jwt = Jwt.withTokenValue("test")
                .header("alg", "none")
                .subject(user.toString())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        try {
            return action.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static String suffix() {
        return String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000_000L, 9_999_999_999_999L));
    }
}
