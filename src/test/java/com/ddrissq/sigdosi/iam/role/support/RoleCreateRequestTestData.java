package com.ddrissq.sigdosi.iam.role.support;

import com.ddrissq.sigdosi.iam.role.dto.RoleCreateRequest;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.DESCRIPTION;
import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.NAME;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RoleCreateRequestTestData {

    public static RoleCreateRequest.RoleCreateRequestBuilder aRequest() {
        return RoleCreateRequest.builder()
                .name(NAME)
                .description(DESCRIPTION);
    }

}
