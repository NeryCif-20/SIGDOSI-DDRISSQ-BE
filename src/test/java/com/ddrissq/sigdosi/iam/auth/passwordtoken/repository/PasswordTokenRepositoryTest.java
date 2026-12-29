package com.ddrissq.sigdosi.iam.auth.passwordtoken.repository;

import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordToken;
import com.ddrissq.sigdosi.iam.auth.support.PasswordTokenTestData;
import com.ddrissq.sigdosi.iam.role.repository.RoleRepository;
import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.iam.user.support.UserProfileTestData;
import com.ddrissq.sigdosi.iam.user.support.UserTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.DIFFERENT_TOKEN_HASH;
import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.TOKEN_HASH;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class PasswordTokenRepositoryTest {

    private final PasswordTokenRepository repository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EntityManager entityManager;

    private User user;

    @BeforeEach
    void setUp() {
        User newUser = UserTestData.aUser()
                .role(roleRepository.save(RoleTestData.aRole().build()))
                .build();
        newUser.setProfile(UserProfileTestData.aProfile().build());
        user = userRepository.save(newUser);
    }

    @Test
    @DisplayName(value = "Solo encuentra tokens vigentes y sin consumir")
    void givenExpiredAndRevokedTokens_whenFindValid_thenReturnsOnlyTheValidOne() {
        // Given
        save(TOKEN_HASH, Instant.now().plusSeconds(600), null);
        save("expired", Instant.now().minusSeconds(60), null);
        save("revoked", Instant.now().plusSeconds(600), Instant.now());
        // When + Then
        assertThat(repository.findValidByTokenHash(TOKEN_HASH)).isPresent();
        assertThat(repository.findValidByTokenHash("expired")).isEmpty();
        assertThat(repository.findValidByTokenHash("revoked")).isEmpty();
    }

    @Test
    @DisplayName(value = "Revoca los tokens activos del usuario")
    void givenActiveToken_whenRevokeAllActiveByUserId_thenItIsNoLongerValid() {
        // Given
        save(TOKEN_HASH, Instant.now().plusSeconds(600), null);
        // When
        repository.revokeAllActiveByUserId(user.getId());
        entityManager.clear();
        // Then
        assertThat(repository.findValidByTokenHash(TOKEN_HASH)).isEmpty();
    }

    @Test
    @DisplayName(value = "Elimina los tokens expirados")
    void givenExpiredToken_whenDeleteAllExpired_thenRemovesOnlyExpiredOnes() {
        // Given
        save(TOKEN_HASH, Instant.now().plusSeconds(600), null);
        save(DIFFERENT_TOKEN_HASH, Instant.now().minusSeconds(60), null);
        // When
        repository.deleteAllExpired();
        entityManager.clear();
        // Then
        assertThat(repository.findAll())
                .extracting(PasswordToken::getTokenHash)
                .containsExactly(TOKEN_HASH);
    }

    private void save(String hash, Instant expiresAt, Instant revokedAt) {
        repository.saveAndFlush(PasswordTokenTestData.aPasswordToken()
                .user(user)
                .tokenHash(hash)
                .expiresAt(expiresAt)
                .revokedAt(revokedAt)
                .build());
    }

}
