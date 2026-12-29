package com.ddrissq.sigdosi.iam.security.authorization;

import com.ddrissq.sigdosi.iam.permission.model.PermissionAction;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;

public record UserAuthority(
        UserStatus status,
        String module,
        PermissionAction action
) {
}
