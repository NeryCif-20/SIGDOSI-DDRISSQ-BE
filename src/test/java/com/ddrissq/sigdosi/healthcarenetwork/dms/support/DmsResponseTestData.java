package com.ddrissq.sigdosi.healthcarenetwork.dms.support;

import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsResponse;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants.ID;
import static com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants.NAME;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DmsResponseTestData {

    public static DmsResponse aResponse() {
        return new DmsResponse(ID, NAME);
    }

}
