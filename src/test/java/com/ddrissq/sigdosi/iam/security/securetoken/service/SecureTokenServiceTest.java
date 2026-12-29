package com.ddrissq.sigdosi.iam.security.securetoken.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class SecureTokenServiceTest {

    private final SecureTokenService service = new SecureTokenServiceImpl(new SecureRandom());

    @Test
    @DisplayName(value = "Genera tokens aleatorios aptos para URL con el tamaño solicitado")
    void givenSize_whenGenerate_thenReturnsUrlSafeRandomToken() {
        // When
        String token = service.generate(32);
        // Then
        assertThat(token).matches("[A-Za-z0-9_-]+");
        assertThat(Base64.getUrlDecoder().decode(token)).hasSize(32);
        assertThat(service.generate(32)).isNotEqualTo(token);
        assertThat(Base64.getUrlDecoder().decode(service.generate())).hasSize(64);
    }

}
