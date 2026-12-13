package com.ddrissq.sigdosi.healthcarenetwork.community.dto;

import com.ddrissq.sigdosi.common.dto.Range;
import lombok.Builder;

@Builder
public record CommunityFiltersResponse(
        Range<Long> population
) {
}
