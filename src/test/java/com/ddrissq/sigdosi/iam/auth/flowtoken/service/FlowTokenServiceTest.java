package com.ddrissq.sigdosi.iam.auth.flowtoken.service;

import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.auth.configuration.AuthProperties;
import com.ddrissq.sigdosi.iam.auth.flowtoken.model.FlowToken;
import com.ddrissq.sigdosi.iam.auth.flowtoken.model.FlowTokenCreateResult;
import com.ddrissq.sigdosi.iam.auth.flowtoken.repository.FlowTokenRepository;
import com.ddrissq.sigdosi.iam.auth.support.FlowTokenTestData;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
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

import java.util.Optional;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.*;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(value = MockitoExtension.class)
class FlowTokenServiceTest {

    @Mock
    private FlowTokenRepository repository;

    @Mock
    private SecureTokenService tokenService;

    @Mock
    private AuthProperties props;

    @Mock
    private HashService hashService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FlowTokenServiceImpl service;

    @Test
    @DisplayName(value = "Crea un token de inicio de sesión guardando solo su hash")
    void givenUser_whenCreate_thenStoresHashedToken() {
        // Given
        User user = UserTestData.aUser()
                .build();
        given(tokenService.generate(32)).willReturn(TOKEN);
        given(hashService.digestHex(TOKEN, "SHA-256")).willReturn(TOKEN_HASH);
        given(props.flowToken())
                .willReturn(new ApplicationProperties.PersistentTokenProperties(TIME_TO_LIVE, null));
        // When
        FlowTokenCreateResult result = service.create(user);
        // Then
        ArgumentCaptor<FlowToken> captor = ArgumentCaptor.forClass(FlowToken.class);
        verify(tokenService).generate(32);
        verify(hashService).digestHex(TOKEN, "SHA-256");
        verify(repository).save(captor.capture());
        assertThat(result.token()).isEqualTo(TOKEN);
        assertThat(captor.getValue().getTokenHash()).isEqualTo(TOKEN_HASH);
        assertThat(captor.getValue().getUser()).isSameAs(user);
    }

    @Test
    @DisplayName(value = "Devuelve el token vigente tras bloquear a su usuario")
    void givenValidToken_whenGetByToken_thenReturnsIt() {
        // Given
        FlowToken flowToken = FlowTokenTestData.aFlowToken()
                .build();
        given(hashService.digestHex(TOKEN, "SHA-256")).willReturn(TOKEN_HASH);
        given(repository.findUserIdByTokenHash(TOKEN_HASH)).willReturn(Optional.of(ID));
        given(repository.findValidByTokenHashAndStep(TOKEN_HASH)).willReturn(Optional.of(flowToken));
        // When
        FlowToken result = service.getByTokenOrThrow(TOKEN);
        // Then
        assertThat(result).isSameAs(flowToken);
        verify(repository).findUserIdByTokenHash(TOKEN_HASH);
        verify(repository).findValidByTokenHashAndStep(TOKEN_HASH);
        verify(userRepository).findSharedById(ID);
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
