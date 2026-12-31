package dev.lucalpg.phonemod.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Properties;

public final class PhoneTimeSettings {
    public record ZoneOption(String label, String id) {}
    public record CountryOption(String name, List<ZoneOption> zones) {}

    private static final List<CountryOption> COUNTRIES = List.of(
        new CountryOption("Germany", List.of(new ZoneOption("Berlin", "Europe/Berlin"))),
        new CountryOption("Canada", List.of(
            new ZoneOption("Toronto / Eastern", "America/Toronto"),
            new ZoneOption("Winnipeg / Central", "America/Winnipeg"),
            new ZoneOption("Edmonton / Mountain", "America/Edmonton"),
            new ZoneOption("Vancouver / Pacific", "America/Vancouver"),
            new ZoneOption("Halifax / Atlantic", "America/Halifax"),
            new ZoneOption("St. John's / Newfoundland", "America/St_Johns"))),
        new CountryOption("USA", List.of(
            new ZoneOption("New York / Eastern", "America/New_York"),
            new ZoneOption("Chicago / Central", "America/Chicago"),
            new ZoneOption("Denver / Mountain", "America/Denver"),
            new ZoneOption("Los Angeles / Pacific", "America/Los_Angeles"),
            new ZoneOption("Anchorage / Alaska", "America/Anchorage"),
            new ZoneOption("Honolulu / Hawaii", "Pacific/Honolulu")))
    );

    private static String zoneId = "Europe/Berlin";
    private static boolean use24Hour = true;

    private PhoneTimeSettings() {}

    public static List<CountryOption> getCountries() { return COUNTRIES; }

    public static int getCountryIndex() {
        for (int i = 0; i < COUNTRIES.size(); i++)
            for (ZoneOption zone : COUNTRIES.get(i).zones())
                if (zone.id().equals(zoneId)) return i;
        return 0;
    }

    public static int getZoneIndex() {
        List<ZoneOption> zones = COUNTRIES.get(getCountryIndex()).zones();
        for (int i = 0; i < zones.size(); i++) if (zones.get(i).id().equals(zoneId)) return i;
        return 0;
    }

    public static String getZoneLabel() {
        return COUNTRIES.get(getCountryIndex()).zones().get(getZoneIndex()).label();
    }

    public static String getZoneId() { return zoneId; }

    public static void selectCountry(int index) {
        int safe = Math.floorMod(index, COUNTRIES.size());
        zoneId = COUNTRIES.get(safe).zones().get(0).id();
        save();
    }

    public static void selectZone(int index) {
        List<ZoneOption> zones = COUNTRIES.get(getCountryIndex()).zones();
        zoneId = zones.get(Math.floorMod(index, zones.size())).id();
        save();
    }

    public static void set24Hour(boolean value) { use24Hour = value; save(); }
    public static boolean is24Hour() { return use24Hour; }

    public static String getCurrentTime() {
        DateTimeFormatter format = DateTimeFormatter.ofPattern(use24Hour ? "HH:mm" : "h:mm a");
        return ZonedDateTime.now(ZoneId.of(zoneId)).format(format);
    }

    public static void load() {
        Path path = configPath();
        if (!Files.exists(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            String candidate = p.getProperty("zone", zoneId);
            if (ZoneId.getAvailableZoneIds().contains(candidate)) zoneId = candidate;
            use24Hour = Boolean.parseBoolean(p.getProperty("24hour", "true"));
        } catch (IOException ignored) {}
    }

    private static void save() {
        Path path = configPath();
        try {
            Files.createDirectories(path.getParent());
            Properties p = new Properties();
            p.setProperty("zone", zoneId);
            p.setProperty("24hour", Boolean.toString(use24Hour));
            try (OutputStream out = Files.newOutputStream(path)) { p.store(out, "Phone time settings"); }
        } catch (IOException ignored) {}
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("phonemod-time.properties");
    }
}
