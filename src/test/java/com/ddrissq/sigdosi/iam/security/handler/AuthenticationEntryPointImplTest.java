package com.ddrissq.sigdosi.iam.security.handler;

import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.security.jwt.configuration.JwtConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(value = MockitoExtension.class)
class AuthenticationEntryPointImplTest {

    private final ObjectMapper mapper = JsonMapper.builder()
            .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
            .build();

    @Mock
    private MessageService messageService;

    static Stream<Arguments> exceptions() {
        JwtValidationException expired = new JwtValidationException(
                "expired", List.of(new OAuth2Error(JwtConfiguration.TOKEN_EXPIRED_ERROR)));
        return Stream.of(
                Arguments.of(new InsufficientAuthenticationException("x"),
                        IamErrorDescriptor.AUTHENTICATION_REQUIRED),
                Arguments.of(new InvalidBearerTokenException("x"), IamErrorDescriptor.TOKEN_INVALID),
                Arguments.of(new InvalidBearerTokenException("x", expired), IamErrorDescriptor.TOKEN_EXPIRED),
                Arguments.of(new DisabledException("x"), IamErrorDescriptor.AUTHENTICATION_DISABLED));
    }

    @ParameterizedTest
    @MethodSource(value = "exceptions")
    @DisplayName(value = "Responde 401 con el código que corresponde a cada fallo de autenticación")
    void givenAuthenticationFailure_whenCommence_thenWritesItsOwnCode(
            AuthenticationException exception,
            IamErrorDescriptor descriptor) throws IOException {
        // Given
        MockHttpServletResponse response = new MockHttpServletResponse();
        // When
        new AuthenticationEntryPointImpl(mapper, messageService).commence(
                new MockHttpServletRequest("GET", "/v1/users/me"), response, exception);
        // Then
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(mapper.readTree(response.getContentAsString()).get("code").asString())
                .isEqualTo(descriptor.code());
    }

}
