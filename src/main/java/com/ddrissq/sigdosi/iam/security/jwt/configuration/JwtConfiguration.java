package com.ddrissq.sigdosi.iam.security.jwt.configuration;

import com.ddrissq.sigdosi.iam.security.authorization.CurrentAuthoritiesConverter;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;

@Configuration
public class JwtConfiguration {

    public static final String TOKEN_EXPIRED_ERROR = "token_expired";

    private static final Duration CLOCK_SKEW = Duration.ofSeconds(60);

    @Bean
    public JwtDecoder jwtDecoder(JwtProperties props) {
        RSAPublicKey publicKey = props.publicKey();
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(),
                expirationValidator()));
        return decoder;
    }

    private OAuth2TokenValidator<Jwt> expirationValidator() {
        return jwt -> {
            Instant expiresAt = jwt.getExpiresAt();
            boolean expired = expiresAt != null
                    && Instant.now().minus(CLOCK_SKEW).isAfter(expiresAt);
            return expired
                    ? OAuth2TokenValidatorResult.failure(new OAuth2Error(TOKEN_EXPIRED_ERROR))
                    : OAuth2TokenValidatorResult.success();
        };
    }

    @Bean
    public JwtEncoder jwtEncoder(JwtProperties props) {
        RSAPublicKey publicKey = props.publicKey();
        RSAPrivateKey privateKey = props.privateKey();
        RSAKey rsaKey = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey)));
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter(
            CurrentAuthoritiesConverter authoritiesConverter) {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter::convert);
        return converter;
    }

}
