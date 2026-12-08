package com.ddrissq.sigdosi.common.file.storage.model;

import lombok.Builder;
import org.springframework.http.MediaType;

@Builder
public record FileMetadata(
        MediaType contentType,
        long contentLength,
        String filename
) {
}
