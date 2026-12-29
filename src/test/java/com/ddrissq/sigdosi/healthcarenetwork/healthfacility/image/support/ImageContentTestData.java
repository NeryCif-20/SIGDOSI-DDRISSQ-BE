package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.HexFormat;

/**
 * Only the signature of each format, which is what the content detection reads.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ImageContentTestData {

    public static byte[] png() {
        return HexFormat.of().parseHex("89504e470d0a1a0a0000000d4948445200000001000000010806000000");
    }

    public static byte[] jpeg() {
        return HexFormat.of().parseHex("ffd8ffe000104a46494600010100000100010000ffd9");
    }

    public static byte[] webp() {
        return HexFormat.of().parseHex("524946461a000000574542505650384c0d0000002f00000000");
    }

    public static byte[] pngOfSize(int size) {
        return Arrays.copyOf(png(), size);
    }

}
