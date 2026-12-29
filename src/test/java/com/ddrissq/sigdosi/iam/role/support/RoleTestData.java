package com.ddrissq.sigdosi.iam.role.support;

import com.ddrissq.sigdosi.iam.role.model.Role;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.DESCRIPTION;
import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.NAME;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RoleTestData {

    public static Role.RoleBuilder aRole() {
        return Role.builder()
                .name(NAME)
                .description(DESCRIPTION);
    }

}
