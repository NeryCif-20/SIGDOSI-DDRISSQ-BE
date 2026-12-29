package com.ddrissq.sigdosi.infrastructure.request.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RequestTestRecords {

    public static UUID healthFacility(JdbcTemplate jdbc) {
        String suffix = number();
        UUID dms = insert(jdbc,
                "INSERT INTO dms (name, created_at, updated_at) VALUES (?, now(), now()) RETURNING id",
                "dms " + suffix);
        UUID riss = insert(jdbc, """
                INSERT INTO riss (dms_id, name, created_at, updated_at) VALUES (?, ?, now(), now()) RETURNING id
                """, dms, "riss " + suffix);
        UUID community = insert(jdbc, """
                INSERT INTO community (riss_id, name, territory, sector, population, created_at, updated_at)
                VALUES (?, ?, 1, 'A', 10, now(), now()) RETURNING id
                """, riss, "comunidad " + suffix);
        UUID type = insert(jdbc, """
                INSERT INTO health_facility_type (code, name, created_at, updated_at)
                VALUES (?, ?, now(), now()) RETURNING id
                """, suffix.substring(3), "tipo " + suffix);
        return insert(jdbc, """
                INSERT INTO health_facility (community_id, health_facility_type_id, is_headquarters, status,
                    total_land_area, building_footprint, available_expansion_area, property_tenure,
                    property_status, created_at, updated_at)
                VALUES (?, ?, false, 'ACTIVE', 100, 50, 10, 'OWN', 'REGISTERED', now(), now()) RETURNING id
                """, community, type);
    }

    public static UUID request(JdbcTemplate jdbc) {
        return insert(jdbc, """
                INSERT INTO request (health_facility_id, reference_code, requester_name, requester_email,
                    requester_phone_number, requester_official_position, requester_functional_position,
                    rooms_to_expand, aproximate_cost, status, requested_date, created_at, updated_at)
                VALUES (?, ?, 'Solicitante', 'solicitante@example.test', '12345678', 'Cargo', 'Puesto',
                    1, 100, 'TO_DO', current_date, now(), now()) RETURNING id
                """, healthFacility(jdbc), number());
    }

    private static UUID insert(JdbcTemplate jdbc, String sql, Object... arguments) {
        return jdbc.queryForObject(sql, UUID.class, arguments);
    }

    private static String number() {
        return String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000_000L, 9_999_999_999_999L));
    }

}
