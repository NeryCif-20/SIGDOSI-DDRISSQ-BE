package com.ddrissq.sigdosi.iam.role.support;

import com.ddrissq.sigdosi.iam.role.dto.RoleResponse;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.Set;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RoleResponseTestData {

    public static RoleResponse.RoleResponseBuilder aResponse() {
        return RoleResponse.builder()
                .id(ID)
                .name(NAME)
                .description(DESCRIPTION)
                .permissions(Set.of());
    }

}
