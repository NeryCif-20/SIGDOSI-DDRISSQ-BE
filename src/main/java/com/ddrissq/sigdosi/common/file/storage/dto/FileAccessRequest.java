package com.ddrissq.sigdosi.common.file.storage.dto;

import com.ddrissq.sigdosi.common.validation.error.ValidationError;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

@Builder
public record FileAccessRequest(
        @NotBlank(message = ValidationError.REQUIRED)
        String path
) {
}
