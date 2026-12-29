package com.ddrissq.sigdosi.iam.auth.cookie.service;

import com.ddrissq.sigdosi.common.cookie.service.CookieService;
import com.ddrissq.sigdosi.iam.auth.cookie.model.AuthCookieNames;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.TIME_TO_LIVE;
import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.TOKEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(value = MockitoExtension.class)
class AuthCookieServiceTest {

    @Mock
    private CookieService cookieService;

    @InjectMocks
    private AuthCookieService service;

    @Test
    @DisplayName(value = "La cookie de renovación expira junto con su token")
    void givenExpiration_whenCreateRefreshTokenCookie_thenUsesRemainingTime() {
        // When
        service.createRefreshTokenCookie(TOKEN, Instant.now().plus(TIME_TO_LIVE));
        // Then
        ArgumentCaptor<Duration> maxAge = ArgumentCaptor.forClass(Duration.class);
        verify(cookieService).create(eq(AuthCookieNames.REFRESH_TOKEN), eq(TOKEN), maxAge.capture());
        assertThat(maxAge.getValue()).isBetween(TIME_TO_LIVE.minusSeconds(5), TIME_TO_LIVE);
    }

    @Test
    @DisplayName(value = "Elimina cada cookie de autenticación por su nombre")
    void givenAuthCookies_whenDelete_thenDeletesByName() {
        // When
        service.deleteRefreshTokenCookie();
        service.deleteFlowTokenCookie();
        // Then
        verify(cookieService).delete(AuthCookieNames.REFRESH_TOKEN);
        verify(cookieService).delete(AuthCookieNames.FLOW_TOKEN);
    }

}
