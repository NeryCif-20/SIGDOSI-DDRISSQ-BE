package com.ddrissq.sigdosi.iam.exception;

import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;

public class RefreshTokenReuseException extends AuthenticationException {

    public RefreshTokenReuseException() {
        super(IamErrorDescriptor.CREDENTIALS_INVALID);
    }

}
