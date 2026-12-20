package com.clearplay.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class TimeUtils {

    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private static final DateTimeFormatter IST_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH).withZone(IST);

    private TimeUtils() {
    }

    public static String formatIst(Instant instant) {
        return IST_FORMAT.format(instant) + " IST";
    }

    /** Fresh up to 2 h old, Aging up to 6 h, otherwise Stale. */
    public static String freshness(long ageMinutes) {
        if (ageMinutes <= 120) {
            return "Fresh";
        }
        if (ageMinutes <= 360) {
            return "Aging";
        }
        return "Stale";
    }
}
