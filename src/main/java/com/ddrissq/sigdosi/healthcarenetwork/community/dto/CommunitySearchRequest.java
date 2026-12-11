package com.ddrissq.sigdosi.healthcarenetwork.community.dto;

import com.ddrissq.sigdosi.common.validation.annotation.CompareFields;
import com.ddrissq.sigdosi.common.validation.annotation.ComparisonOperator;

import java.util.Set;
import java.util.UUID;

@CompareFields(first = "minPopulation", second = "maxPopulation", operator = ComparisonOperator.LESS_THAN)
public record CommunitySearchRequest(
        String search,
        Short territory,
        String sector,
        Long minPopulation,
        Long maxPopulation,
        Set<UUID> dms,
        Set<UUID> riss
) {
}
