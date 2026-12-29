package com.ddrissq.sigdosi.iam.role.support;

import com.ddrissq.sigdosi.iam.role.dto.RoleSearchRequest;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.NAME;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RoleSearchRequestTestData {

    public static RoleSearchRequest.RoleSearchRequestBuilder aRoleSearchRequest() {
        return RoleSearchRequest.builder()
                .search(NAME);
    }

}
