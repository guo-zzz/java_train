package edu.csu.campusloop.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class DecimalUtil {
    private DecimalUtil() {
    }

    public static BigDecimal scale2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static boolean gtZero(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    public static boolean between(BigDecimal value, BigDecimal min, BigDecimal max) {
        return value != null && value.compareTo(min) >= 0 && value.compareTo(max) <= 0;
    }
}
