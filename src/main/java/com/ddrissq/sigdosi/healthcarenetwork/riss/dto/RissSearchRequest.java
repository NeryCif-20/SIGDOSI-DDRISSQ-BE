package com.ddrissq.sigdosi.healthcarenetwork.riss.dto;

import java.util.Set;
import java.util.UUID;

public record RissSearchRequest(
        String search,
        Set<UUID> dms
) {
}
