package com.ddrissq.sigdosi.iam.auth.flowtoken.repository;

import com.ddrissq.sigdosi.iam.auth.flowtoken.model.FlowToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface FlowTokenRepository extends JpaRepository<FlowToken, UUID> {

    @Query("SELECT ft.user.id FROM FlowToken ft WHERE ft.tokenHash = :tokenHash")
    Optional<UUID> findUserIdByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT ft
        FROM FlowToken ft
        WHERE ft.tokenHash = :tokenHash
            AND ft.expiresAt > CURRENT_TIMESTAMP
            AND ft.revokedAt IS NULL
    """)
    Optional<FlowToken> findValidByTokenHashAndStep(String tokenHash);

    @Modifying
    @Query(value = """
    DELETE FROM FlowToken ft
    WHERE ft.expiresAt < CURRENT_TIMESTAMP
    """)
    void deleteAllExpired();

}
