package com.ddrissq.sigdosi.healthcarenetwork.community.support;

import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityResponse;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissResponseTestData;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CommunityResponseTestData {

    public static CommunityResponse.CommunityResponseBuilder aResponse() {
        return CommunityResponse.builder()
                .id(ID)
                .riss(RissResponseTestData.aResponse())
                .name(NAME)
                .territory(TERRITORY)
                .sector(SECTOR)
                .population(POPULATION);
    }

}
