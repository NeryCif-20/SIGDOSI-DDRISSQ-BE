package com.ddrissq.sigdosi.healthcarenetwork.dms.support;

import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants.NAME;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DmsTestData {

    public static Dms.DmsBuilder aDms() {
        return Dms.builder()
                .name(NAME);
    }

}
