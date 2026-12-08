package com.ddrissq.sigdosi.common.file.storage.configuration;

import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.files.storage.s3")
public record S3StorageProperties(
        String bucketName,
        ApplicationProperties.TokenProperties presign
) {
}
