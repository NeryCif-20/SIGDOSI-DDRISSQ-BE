package com.ddrissq.sigdosi.iam.auth.configuration;

import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "auth")
public record AuthProperties(
    ApplicationProperties.PersistentTokenProperties flowToken,
    ApplicationProperties.PersistentTokenProperties passwordToken,
    ApplicationProperties.PersistentTokenProperties refreshToken,
    ApplicationProperties.TokenProperties accessToken
) {



}
