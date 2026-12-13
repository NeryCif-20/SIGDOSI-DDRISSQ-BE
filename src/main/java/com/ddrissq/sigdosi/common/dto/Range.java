package com.ddrissq.sigdosi.common.dto;

import lombok.Builder;

@Builder
public record Range<T>(
        T min, T max
) {
}
