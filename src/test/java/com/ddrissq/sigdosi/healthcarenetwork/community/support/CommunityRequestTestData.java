package com.ddrissq.sigdosi.healthcarenetwork.community.support;

import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityUpdateRequest;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.UUID;

import static com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CommunityRequestTestData {

    public static CommunityCreateRequest aCreateRequest(UUID riss) {
        return new CommunityCreateRequest(riss, NAME, TERRITORY, SECTOR, POPULATION);
    }

    public static CommunityUpdateRequest anEmptyUpdateRequest() {
        return new CommunityUpdateRequest(null, null, null, null, null);
    }

}
