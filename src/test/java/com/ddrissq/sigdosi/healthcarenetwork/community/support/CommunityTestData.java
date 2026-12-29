package com.ddrissq.sigdosi.healthcarenetwork.community.support;

import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CommunityTestData {

    public static Community.CommunityBuilder aCommunity() {
        return Community.builder()
                .name(NAME)
                .territory(TERRITORY)
                .sector(SECTOR)
                .population(POPULATION);
    }

}
