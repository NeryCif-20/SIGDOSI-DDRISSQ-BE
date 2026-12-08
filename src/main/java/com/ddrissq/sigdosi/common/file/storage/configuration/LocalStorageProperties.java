package com.ddrissq.sigdosi.common.file.storage.configuration;

import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

@ConfigurationProperties(prefix = "app.files.storage.local")
public record LocalStorageProperties(
        Path path,
        ApplicationProperties.PersistentTokenProperties fileToken
) {
}
