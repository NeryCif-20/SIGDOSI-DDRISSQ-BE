package com.ddrissq.sigdosi.common.file.storage.repository;

import com.ddrissq.sigdosi.common.file.storage.model.FileToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface FileTokenRepository extends JpaRepository<FileToken, UUID> {

    @Query("""
        SELECT ft
        FROM FileToken ft
        WHERE ft.tokenHash = :tokenHash
            AND ft.expiresAt > CURRENT_TIMESTAMP
    """)
    Optional<FileToken> findValidByTokenHash(String tokenHash);

    @Modifying
    @Query(value = """
    DELETE FROM FileToken ft
    WHERE ft.expiresAt < CURRENT_TIMESTAMP
    """)
    void deleteAllExpiredTokens();

}
