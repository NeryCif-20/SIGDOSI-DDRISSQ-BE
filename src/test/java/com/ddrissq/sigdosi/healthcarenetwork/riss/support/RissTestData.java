package com.ddrissq.sigdosi.healthcarenetwork.riss.support;

import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants.NAME;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RissTestData {

    public static Riss.RissBuilder aRiss() {
        return Riss.builder()
                .name(NAME);
    }

}
