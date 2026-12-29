package com.ddrissq.sigdosi.healthcarenetwork.riss.support;

import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsResponseTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissResponse;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants.ID;
import static com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants.NAME;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RissResponseTestData {

    public static RissResponse aResponse() {
        return new RissResponse(ID, DmsResponseTestData.aResponse(), NAME);
    }

}
