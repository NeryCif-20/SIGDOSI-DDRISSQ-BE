package com.ddrissq.sigdosi.iam.auth.passwordtoken.repository;

import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface PasswordTokenRepository extends JpaRepository<PasswordToken, UUID> {

    @Query("SELECT pt.user.id FROM PasswordToken pt WHERE pt.tokenHash = :tokenHash")
    Optional<UUID> findUserIdByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT pt
        FROM PasswordToken pt
        WHERE pt.tokenHash = :tokenHash
            AND pt.expiresAt > CURRENT_TIMESTAMP
            AND pt.revokedAt IS NULL
    """)
    Optional<PasswordToken> findValidByTokenHash(String tokenHash);

    @Modifying
    @Query("""
        UPDATE PasswordToken pt
        SET pt.revokedAt = CURRENT_TIMESTAMP
        WHERE pt.user.id = :userId
            AND pt.revokedAt IS NULL
            AND pt.expiresAt > CURRENT_TIMESTAMP
    """)
    void revokeAllActiveByUserId(UUID userId);

    @Modifying
    @Query(value = """
    DELETE FROM PasswordToken pt
    WHERE pt.expiresAt < CURRENT_TIMESTAMP
    """)
    void deleteAllExpired();

}
