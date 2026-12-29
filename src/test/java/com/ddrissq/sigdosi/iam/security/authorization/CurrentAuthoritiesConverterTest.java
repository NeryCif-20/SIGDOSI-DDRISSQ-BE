package com.ddrissq.sigdosi.iam.security.authorization;

import com.ddrissq.sigdosi.iam.permission.model.PermissionAction;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import java.util.List;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(value = MockitoExtension.class)
class CurrentAuthoritiesConverterTest {

    @Mock
    private UserRepository repository;

    @InjectMocks
    private CurrentAuthoritiesConverter converter;

    @Test
    @DisplayName(value = "Obtiene las autoridades vigentes del usuario en la base de datos")
    void givenActiveUser_whenConvert_thenReturnsCurrentAuthorities() {
        // Given
        given(repository.findAuthoritiesById(ID)).willReturn(List.of(
                new UserAuthority(UserStatus.ACTIVE, "DMS", PermissionAction.READ),
                new UserAuthority(UserStatus.ACTIVE, null, null)));
        // When + Then
        assertThat(converter.convert(jwt(ID.toString())))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("DMS_READ");
        verify(repository).findAuthoritiesById(ID);
    }

    @Test
    @DisplayName(value = "Rechaza el token de un usuario deshabilitado")
    void givenDisabledUser_whenConvert_thenThrowsDisabledException() {
        // Given
        given(repository.findAuthoritiesById(ID))
                .willReturn(List.of(new UserAuthority(UserStatus.DISABLED, null, null)));
        // When + Then
        assertThatThrownBy(() -> converter.convert(jwt(ID.toString())))
                .isInstanceOf(DisabledException.class);
        verify(repository).findAuthoritiesById(ID);
    }

    @Test
    @DisplayName(value = "Rechaza el token de un usuario inexistente")
    void givenUnknownSubject_whenConvert_thenThrowsInvalidBearerToken() {
        // When + Then
        assertThatThrownBy(() -> converter.convert(jwt(ID.toString())))
                .isInstanceOf(InvalidBearerTokenException.class);
        verify(repository).findAuthoritiesById(ID);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "not-a-uuid")
    @DisplayName(value = "Rechaza un token sin un sujeto válido")
    void givenInvalidSubject_whenConvert_thenThrowsInvalidBearerToken(String subject) {
        // When + Then
        assertThatThrownBy(() -> converter.convert(jwt(subject)))
                .isInstanceOf(InvalidBearerTokenException.class);
        verifyNoInteractions(repository);
    }

    private Jwt jwt(String subject) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("scope", "none");
        if (subject != null) {
            builder.subject(subject);
        }
        return builder.build();
    }

}
