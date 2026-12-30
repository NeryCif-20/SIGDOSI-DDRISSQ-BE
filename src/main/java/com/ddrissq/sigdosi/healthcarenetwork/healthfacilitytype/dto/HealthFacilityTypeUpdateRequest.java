package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto;

import com.ddrissq.sigdosi.common.validation.annotation.NullableNotBlank;
import com.ddrissq.sigdosi.common.validation.error.ValidationError;
import jakarta.validation.constraints.Size;

public record HealthFacilityTypeUpdateRequest(
        @NullableNotBlank
        @Size(min = 1, max = 10, message = ValidationError.SIZE)
        String code,
        @NullableNotBlank
        @Size(min = 1, max = 25, message = ValidationError.SIZE)
        String name
) {
}
