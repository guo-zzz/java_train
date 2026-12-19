package edu.csu.campusloop.util;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class TimeUtil {
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    public static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);

    private TimeUtil() {
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }

    public static String format(LocalDateTime value) {
        return value.format(FORMATTER);
    }

    public static boolean inFuture(LocalDateTime value) {
        return value != null && value.isAfter(now());
    }
}
