package edu.csu.campusloop.common;

import java.util.Locale;

public enum Role {
    STUDENT, CLUB, ADMIN;

    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Role fromCode(String code) {
        return valueOf(code.toUpperCase(Locale.ROOT));
    }
}
