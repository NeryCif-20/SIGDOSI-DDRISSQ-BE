package com.ddrissq.sigdosi.iam.auth.refreshtoken.model;

import com.ddrissq.sigdosi.iam.auth.support.RefreshTokenTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RefreshTokenTest {

    @Test
    @DisplayName(value = "Distingue un token vigente de uno expirado y de uno revocado")
    void givenRefreshTokens_whenCheckState_thenReflectsExpirationAndRevocation() {
        // Given
        RefreshToken valid = RefreshTokenTestData.aRefreshToken()
                .build();
        RefreshToken expired = RefreshTokenTestData.aRefreshToken()
                .expiresAt(Instant.now().minusSeconds(1))
                .build();
        RefreshToken revoked = RefreshTokenTestData.aRefreshToken()
                .revokedAt(Instant.now())
                .build();
        // When + Then
        assertThat(valid.isExpired()).isFalse();
        assertThat(valid.isRevoked()).isFalse();
        assertThat(expired.isExpired()).isTrue();
        assertThat(revoked.isRevoked()).isTrue();
    }

}
