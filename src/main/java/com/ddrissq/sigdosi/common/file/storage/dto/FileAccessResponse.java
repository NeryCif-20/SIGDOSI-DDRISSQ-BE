package com.ddrissq.sigdosi.common.file.storage.dto;

import com.ddrissq.sigdosi.common.file.configuration.FileProperties;
import lombok.Builder;

@Builder
public record FileAccessResponse(
        String url,
        FileProperties.StorageProperties.StorageType type,
        String contentType,
        long contentLength,
        String filename
) {
}
