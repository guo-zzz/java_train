package edu.csu.campusloop.util;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

public final class IdGen {
    private static final SecureRandom RANDOM = new SecureRandom();

    private IdGen() {
    }

    public static String orderNo() {
        return "O" + HexFormat.of().formatHex(RANDOM.generateSeed(15));
    }

    public static String groupNo() {
        return "S" + HexFormat.of().formatHex(RANDOM.generateSeed(15));
    }

    public static String certificateNo() {
        return "D" + HexFormat.of().formatHex(RANDOM.generateSeed(15));
    }

    public static String token() {
        byte[] value = new byte[32];
        RANDOM.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
}
