package com.ddrissq.sigdosi.iam.auth.refreshtoken.service;

import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.auth.configuration.AuthProperties;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshToken;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshTokenIssueResult;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.repository.RefreshTokenRepository;
import com.ddrissq.sigdosi.iam.auth.support.RefreshTokenTestData;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import com.ddrissq.sigdosi.iam.exception.RefreshTokenReuseException;
import com.ddrissq.sigdosi.iam.security.securetoken.service.SecureTokenService;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.iam.user.support.UserTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.*;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(value = MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository repository;

    @Mock
    private SecureTokenService tokenService;

    @Mock
    private AuthProperties props;

    @Mock
    private HashService hashService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RefreshTokenServiceImpl service;

    @Test
    @DisplayName(value = "Emite un token en una familia nueva guardando solo su hash")
    void givenUser_whenCreate_thenStoresHashedTokenInNewFamily() {
        // Given
        User user = UserTestData.aUser()
                .build();
        givenIssue();
        // When
        RefreshTokenIssueResult result = service.create(user);
        // Then
        RefreshToken saved = savedToken();
        assertThat(result.token()).isEqualTo(TOKEN);
        assertThat(saved.getTokenHash()).isEqualTo(TOKEN_HASH);
        assertThat(saved.getFamilyId()).isNotNull();
        assertThat(saved.getExpiresAt()).isAfter(Instant.now());
    }

    @Test
    @DisplayName(value = "Rotar revoca el token usado y conserva su familia")
    void givenRefreshToken_whenRotate_thenRevokesItAndKeepsFamily() {
        // Given
        RefreshToken refreshToken = RefreshTokenTestData.aRefreshToken()
                .build();
        givenIssue();
        // When
        service.rotate(refreshToken);
        // Then
        assertThat(refreshToken.isRevoked()).isTrue();
        assertThat(savedToken().getFamilyId()).isEqualTo(FAMILY_ID);
    }

    @Test
    @DisplayName(value = "Devuelve el token vigente tras bloquear a su usuario y su familia")
    void givenValidToken_whenGetByToken_thenReturnsItAfterLocking() {
        // Given
        RefreshToken refreshToken = givenStored(RefreshTokenTestData.aRefreshToken().build());
        given(repository.findUserIdByTokenHash(TOKEN_HASH)).willReturn(Optional.of(ID));
        // When
        RefreshToken result = service.getByTokenOrThrow(TOKEN);
        // Then
        assertThat(result).isSameAs(refreshToken);
        verify(repository).findUserIdByTokenHash(TOKEN_HASH);
        verify(userRepository).findSharedById(ID);
        verify(repository).findFirstByFamilyIdOrderByCreatedAtAscIdAsc(FAMILY_ID);
    }

    @Test
    @DisplayName(value = "La reutilización de un token revocado revoca toda la familia")
    void givenRevokedToken_whenGetByToken_thenRevokesFamily() {
        // Given
        givenStored(RefreshTokenTestData.aRefreshToken().revokedAt(Instant.now()).build());
        // When + Then
        assertThatThrownBy(() -> service.getByTokenOrThrow(TOKEN))
                .isInstanceOf(RefreshTokenReuseException.class)
                .hasMessage(IamErrorDescriptor.CREDENTIALS_INVALID.messageKey())
                .hasFieldOrPropertyWithValue("title", IamErrorDescriptor.CREDENTIALS_INVALID.titleKey())
                .hasFieldOrPropertyWithValue("code", IamErrorDescriptor.CREDENTIALS_INVALID.code());
        verify(repository).revokeAllByFamilyId(FAMILY_ID);
    }

    @Test
    @DisplayName(value = "Rechaza un token expirado sin revocar la familia")
    void givenExpiredToken_whenGetByToken_thenThrowsAuthenticationException() {
        // Given
        givenStored(RefreshTokenTestData.aRefreshToken().expiresAt(Instant.now().minusSeconds(1)).build());
        // When + Then
        assertThatThrownBy(() -> service.getByTokenOrThrow(TOKEN))
                .isExactlyInstanceOf(AuthenticationException.class)
                .hasMessage(IamErrorDescriptor.CREDENTIALS_INVALID.messageKey())
                .hasFieldOrPropertyWithValue("title", IamErrorDescriptor.CREDENTIALS_INVALID.titleKey())
                .hasFieldOrPropertyWithValue("code", IamErrorDescriptor.CREDENTIALS_INVALID.code());
        verify(repository, never()).revokeAllByFamilyId(any());
    }

    @Test
    @DisplayName(value = "Rechaza un token desconocido")
    void givenUnknownToken_whenGetByToken_thenThrowsAuthenticationException() {
        // Given
        given(hashService.digestHex(TOKEN, "SHA-256")).willReturn(TOKEN_HASH);
        // When + Then
        assertThatThrownBy(() -> service.getByTokenOrThrow(TOKEN))
                .isExactlyInstanceOf(AuthenticationException.class)
                .hasMessage(IamErrorDescriptor.CREDENTIALS_INVALID.messageKey())
                .hasFieldOrPropertyWithValue("title", IamErrorDescriptor.CREDENTIALS_INVALID.titleKey())
                .hasFieldOrPropertyWithValue("code", IamErrorDescriptor.CREDENTIALS_INVALID.code());
        verify(repository).findUserIdByTokenHash(TOKEN_HASH);
    }

    @Test
    @DisplayName(value = "Cerrar una sesión revoca la familia del token")
    void givenKnownToken_whenRevokeFamily_thenRevokesIt() {
        // Given
        givenStored(RefreshTokenTestData.aRefreshToken().build());
        // When
        service.revokeFamilyByToken(TOKEN);
        // Then
        verify(repository).revokeAllByFamilyId(FAMILY_ID);
    }

    @Test
    @DisplayName(value = "Cerrar una sesión desconocida no revoca nada")
    void givenUnknownToken_whenRevokeFamily_thenDoesNothing() {
        // Given
        given(hashService.digestHex(TOKEN, "SHA-256")).willReturn(TOKEN_HASH);
        // When
        service.revokeFamilyByToken(TOKEN);
        // Then
        verify(hashService).digestHex(TOKEN, "SHA-256");
        verify(repository, never()).revokeAllByFamilyId(any());
    }

    private RefreshToken givenStored(RefreshToken refreshToken) {
        given(hashService.digestHex(TOKEN, "SHA-256")).willReturn(TOKEN_HASH);
        given(repository.findFamilyIdByTokenHash(TOKEN_HASH)).willReturn(Optional.of(FAMILY_ID));
        given(repository.findByTokenHash(TOKEN_HASH)).willReturn(Optional.of(refreshToken));
        return refreshToken;
    }

    private void givenIssue() {
        given(tokenService.generate()).willReturn(TOKEN);
        given(hashService.digestHex(TOKEN, "SHA-256")).willReturn(TOKEN_HASH);
        given(props.refreshToken())
                .willReturn(new ApplicationProperties.PersistentTokenProperties(TIME_TO_LIVE, null));
    }

    private RefreshToken savedToken() {
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

}
