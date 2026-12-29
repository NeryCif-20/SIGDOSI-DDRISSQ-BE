package com.ddrissq.sigdosi.iam.auth.refreshtoken.repository;

import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Query("SELECT rt.familyId FROM RefreshToken rt WHERE rt.tokenHash = :tokenHash")
    Optional<UUID> findFamilyIdByTokenHash(String tokenHash);

    @Query("SELECT rt.user.id FROM RefreshToken rt WHERE rt.tokenHash = :tokenHash")
    Optional<UUID> findUserIdByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findFirstByFamilyIdOrderByCreatedAtAscIdAsc(UUID familyId);

    @Modifying
    @Query(value = """
        UPDATE RefreshToken rt
        SET rt.revokedAt = CURRENT_TIMESTAMP
        WHERE rt.familyId = :familyId
            AND rt.revokedAt IS NULL
    """)
    void revokeAllByFamilyId(UUID familyId);

    @Modifying
    @Query(value = """
        UPDATE RefreshToken rt
        SET rt.revokedAt = CURRENT_TIMESTAMP
        WHERE rt.user.id = :userId
            AND rt.revokedAt IS NULL
            AND rt.expiresAt > CURRENT_TIMESTAMP
    """)
    void revokeAllByUserId(UUID userId);

    @Modifying
    @Query(value = """
    DELETE FROM RefreshToken rt
    WHERE rt.expiresAt < CURRENT_TIMESTAMP
        AND (
            rt.createdAt > (
                SELECT MIN(oldest.createdAt) FROM RefreshToken oldest
                WHERE oldest.familyId = rt.familyId)
            OR NOT EXISTS (
                SELECT 1 FROM RefreshToken alive
                WHERE alive.familyId = rt.familyId AND alive.expiresAt >= CURRENT_TIMESTAMP))
    """)
    void deleteAllExpired();

}
