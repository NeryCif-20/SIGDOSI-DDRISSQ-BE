package com.ddrissq.sigdosi.iam.role.support;

import com.ddrissq.sigdosi.iam.role.dto.RoleUpdateRequest;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RoleUpdateRequestTestData {

    public static RoleUpdateRequest.RoleUpdateRequestBuilder aRequest() {
        return RoleUpdateRequest.builder();
    }

}
