package com.ddrissq.sigdosi.iam.auth.refreshtoken.repository;

import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshToken;
import com.ddrissq.sigdosi.iam.auth.support.RefreshTokenTestData;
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
import java.util.List;
import java.util.UUID;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.FAMILY_ID;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class RefreshTokenRepositoryTest {

    private final RefreshTokenRepository repository;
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
    @DisplayName(value = "Revoca únicamente los tokens de la familia indicada")
    void givenTwoFamilies_whenRevokeAllByFamilyId_thenRevokesOnlyThatFamily() {
        // Given
        RefreshToken revoked = save("first", FAMILY_ID, false);
        RefreshToken untouched = save("second", UUID.randomUUID(), false);
        // When
        repository.revokeAllByFamilyId(FAMILY_ID);
        entityManager.clear();
        // Then
        assertThat(isRevoked(revoked)).isTrue();
        assertThat(isRevoked(untouched)).isFalse();
    }

    @Test
    @DisplayName(value = "Revoca los tokens vigentes del usuario")
    void givenUserTokens_whenRevokeAllByUserId_thenRevokesActiveOnes() {
        // Given
        RefreshToken active = save("first", FAMILY_ID, false);
        RefreshToken expired = save("second", UUID.randomUUID(), true);
        // When
        repository.revokeAllByUserId(user.getId());
        entityManager.clear();
        // Then
        assertThat(isRevoked(active)).isTrue();
        assertThat(isRevoked(expired)).isFalse();
    }

    @Test
    @DisplayName(value = "La limpieza conserva el token más antiguo de una familia que sigue viva")
    void givenExpiredTokens_whenDeleteAllExpired_thenKeepsTheLockOfLiveFamilies() {
        // Given
        RefreshToken oldest = save("oldest", FAMILY_ID, true);
        RefreshToken middle = save("middle", FAMILY_ID, true);
        RefreshToken current = save("current", FAMILY_ID, false);
        RefreshToken dead = save("dead", UUID.randomUUID(), true);
        // When
        repository.deleteAllExpired();
        entityManager.clear();
        // Then
        assertThat(repository.findAllById(List.of(
                oldest.getId(), middle.getId(), current.getId(), dead.getId())))
                .extracting(RefreshToken::getTokenHash)
                .containsExactlyInAnyOrder("oldest", "current");
    }

    private RefreshToken save(String hash, UUID family, boolean expired) {
        return repository.saveAndFlush(RefreshTokenTestData.aRefreshToken()
                .user(user)
                .tokenHash(hash)
                .familyId(family)
                .expiresAt(Instant.now().plusSeconds(expired ? -60 : 600))
                .build());
    }

    private boolean isRevoked(RefreshToken token) {
        return repository.findById(token.getId()).orElseThrow().isRevoked();
    }

}
