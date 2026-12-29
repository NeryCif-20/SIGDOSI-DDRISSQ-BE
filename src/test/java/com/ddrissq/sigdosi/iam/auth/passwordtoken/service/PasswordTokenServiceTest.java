package com.ddrissq.sigdosi.iam.auth.passwordtoken.service;

import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.auth.configuration.AuthProperties;
import com.ddrissq.sigdosi.iam.auth.model.PasswordSetupAction;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordToken;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordTokenCreateResult;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.repository.PasswordTokenRepository;
import com.ddrissq.sigdosi.iam.auth.support.PasswordTokenTestData;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import com.ddrissq.sigdosi.iam.security.securetoken.service.SecureTokenService;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.iam.user.support.UserTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.*;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;

@ExtendWith(value = MockitoExtension.class)
class PasswordTokenServiceTest {

    @Mock
    private PasswordTokenRepository repository;

    @Mock
    private SecureTokenService tokenService;

    @Mock
    private AuthProperties props;

    @Mock
    private HashService hashService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PasswordTokenServiceImpl service;

    @Test
    @DisplayName(value = "Revoca los tokens anteriores antes de guardar uno nuevo")
    void givenUser_whenCreate_thenRevokesPreviousTokens() {
        // Given
        User user = UserTestData.aUser()
                .build();
        user.setId(ID);
        given(tokenService.generate(32)).willReturn(TOKEN);
        given(hashService.digestHex(TOKEN, "SHA-256")).willReturn(TOKEN_HASH);
        given(props.passwordToken())
                .willReturn(new ApplicationProperties.PersistentTokenProperties(TIME_TO_LIVE, null));
        // When
        PasswordTokenCreateResult result = service.create(user, PasswordSetupAction.RESET);
        // Then
        verify(tokenService).generate(32);
        verify(hashService).digestHex(TOKEN, "SHA-256");
        InOrder order = inOrder(repository);
        order.verify(repository).revokeAllActiveByUserId(ID);
        order.verify(repository).save(any(PasswordToken.class));
        assertThat(result.token()).isEqualTo(TOKEN);
        assertThat(result.purpose()).isEqualTo(PasswordSetupAction.RESET);
    }

    @Test
    @DisplayName(value = "Revoca los tokens activos de un usuario")
    void givenUser_whenRevokeAll_thenRevokesActiveTokens() {
        // When
        service.revokeAllByUser(ID);
        // Then
        verify(repository).revokeAllActiveByUserId(ID);
    }

    @Test
    @DisplayName(value = "Devuelve el token vigente tras bloquear a su usuario")
    void givenValidToken_whenGetByToken_thenReturnsIt() {
        // Given
        PasswordToken passwordToken = PasswordTokenTestData.aPasswordToken()
                .build();
        given(hashService.digestHex(TOKEN, "SHA-256")).willReturn(TOKEN_HASH);
        given(repository.findUserIdByTokenHash(TOKEN_HASH)).willReturn(Optional.of(ID));
        given(repository.findValidByTokenHash(TOKEN_HASH)).willReturn(Optional.of(passwordToken));
        // When
        PasswordToken result = service.getByTokenOrThrow(TOKEN);
        // Then
        assertThat(result).isSameAs(passwordToken);
        verify(repository).findUserIdByTokenHash(TOKEN_HASH);
        verify(repository).findValidByTokenHash(TOKEN_HASH);
        verify(userRepository).findLockedById(ID);
    }

    @Test
    @DisplayName(value = "Rechaza un token inexistente, expirado o consumido")
    void givenInvalidToken_whenGetByToken_thenThrowsAuthenticationException() {
        // Given
        given(hashService.digestHex(TOKEN, "SHA-256")).willReturn(TOKEN_HASH);
        // When + Then
        assertThatThrownBy(() -> service.getByTokenOrThrow(TOKEN))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage(IamErrorDescriptor.CREDENTIALS_INVALID.messageKey())
                .hasFieldOrPropertyWithValue("title", IamErrorDescriptor.CREDENTIALS_INVALID.titleKey())
                .hasFieldOrPropertyWithValue("code", IamErrorDescriptor.CREDENTIALS_INVALID.code());
        verify(hashService).digestHex(TOKEN, "SHA-256");
    }

}
