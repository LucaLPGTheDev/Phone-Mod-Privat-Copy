package dev.lucalpg.phonemod.client;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class PhoneTimeSettings {
    private static ZoneId zone = ZoneId.systemDefault();
    private static boolean use24Hour = false;

    private PhoneTimeSettings() {}

    public static boolean setZone(String id) {
        try {
            zone = ZoneId.of(id);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static String getZoneId() {
        return zone.getId();
    }

    public static void set24Hour(boolean enabled) {
        use24Hour = enabled;
    }

    public static boolean is24Hour() {
        return use24Hour;
    }

    public static String now() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(
                use24Hour ? "HH:mm" : "h:mm a", Locale.US);
        return ZonedDateTime.now(zone).format(formatter);
    }

    public static String format(long epochMillis) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(
                use24Hour ? "HH:mm" : "h:mm a", Locale.US);
        return DateTimeFormatter.ofPattern(use24Hour ? "HH:mm" : "h:mm a", Locale.US)
                .withZone(zone).format(java.time.Instant.ofEpochMilli(epochMillis));
    }
}
