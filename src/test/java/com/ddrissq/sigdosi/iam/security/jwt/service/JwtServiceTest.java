package com.ddrissq.sigdosi.iam.security.jwt.service;

import com.ddrissq.sigdosi.iam.security.jwt.configuration.JwtConfiguration;
import com.ddrissq.sigdosi.iam.security.jwt.configuration.JwtProperties;
import com.ddrissq.sigdosi.iam.security.jwt.model.JwtGenerateData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.ID;
import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    @Test
    @DisplayName(value = "Firma un token que el decodificador de la aplicación acepta")
    void givenData_whenGenerate_thenReturnsDecodableToken() throws NoSuchAlgorithmException {
        // Given
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keys = generator.generateKeyPair();
        JwtConfiguration configuration = new JwtConfiguration();
        JwtProperties props = new JwtProperties(
                (RSAPrivateKey) keys.getPrivate(), (RSAPublicKey) keys.getPublic());
        JwtService service = new JwtServiceImpl(configuration.jwtEncoder(props));
        // When
        String token = service.generate(JwtGenerateData.builder()
                .subject(ID.toString())
                .timeToLive(Duration.ofMinutes(15))
                .claim("sample", "value")
                .build());
        // Then
        Jwt jwt = configuration.jwtDecoder(props).decode(token);
        assertThat(jwt.getSubject()).isEqualTo(ID.toString());
        assertThat(jwt.getClaimAsString("sample")).isEqualTo("value");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
    }

}
