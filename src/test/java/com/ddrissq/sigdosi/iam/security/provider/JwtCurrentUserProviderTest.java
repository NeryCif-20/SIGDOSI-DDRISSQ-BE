package com.ddrissq.sigdosi.iam.security.provider;

import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(value = MockitoExtension.class)
class JwtCurrentUserProviderTest {

    @Mock
    private MessageService messageService;

    @InjectMocks
    private JwtCurrentUserProviderImpl provider;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName(value = "Obtiene el usuario y sus autoridades del contexto de seguridad")
    void givenJwtAuthentication_whenRead_thenReturnsUserAndAuthorities() {
        // Given
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(ID.toString())
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, AuthorityUtils.createAuthorityList("DMS_READ")));
        // When + Then
        assertThat(provider.getUserId()).isEqualTo(ID);
        assertThat(provider.getAuthorities()).containsExactly("DMS_READ");
    }

    @Test
    @DisplayName(value = "Falla cuando no hay una autenticación con JWT")
    void givenNoAuthentication_whenGetUserId_thenThrowsAuthenticationException() {
        // When + Then
        assertThatThrownBy(() -> provider.getUserId())
                .isInstanceOf(AuthenticationException.class)
                .hasMessage(IamErrorDescriptor.CREDENTIALS_INVALID.messageKey())
                .hasFieldOrPropertyWithValue("title", IamErrorDescriptor.CREDENTIALS_INVALID.titleKey())
                .hasFieldOrPropertyWithValue("code", IamErrorDescriptor.CREDENTIALS_INVALID.code());
    }

}
