package com.ddrissq.sigdosi.iam.user.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class UserTestConstants {

    public static final UUID ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    public static final UUID DIFFERENT_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");
    public static final String EMAIL = "sample@example.test";
    public static final String DIFFERENT_EMAIL = "example@example.test";
    public static final String CUI = "1234567890101";
    public static final String DIFFERENT_CUI = "9876543210101";
    public static final String FIRST_NAME = "Sample";
    public static final String LAST_NAME = "Person";
    public static final String PHONE_NUMBER = "12345678";
    public static final String DIFFERENT_PHONE_NUMBER = "87654321";
    public static final String PASSWORD = "Sample-password-1!";
    public static final String PASSWORD_HASH = "sample-password-hash";

}
