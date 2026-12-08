package com.ddrissq.sigdosi.common.file.storage.dto;

import com.ddrissq.sigdosi.common.file.configuration.FileProperties;
import lombok.Builder;
import org.springframework.http.MediaType;

@Builder
public record FileAccessResponse(
        String url,
        FileProperties.StorageProperties.StorageType type,
        MediaType contentType,
        long contentLength,
        String filename
) {
}
