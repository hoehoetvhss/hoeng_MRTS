package com.hoeng.mrts.config;

import java.time.ZoneId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record MrtsConfig(
        boolean enabled,
        int updateIntervalTicks,
        boolean syncMoonPhase,
        boolean preventSleepSkip,
        String timezone,
        GeoLocation defaultLocation,
        Map<String, WorldSyncConfig> worlds
) {
    public static final String DEFAULT_TIMEZONE = "Asia/Seoul";

    public MrtsConfig {
        if (updateIntervalTicks < 1) {
            throw new IllegalArgumentException("updateIntervalTicks must be >= 1: " + updateIntervalTicks);
        }
        Objects.requireNonNull(timezone, "timezone must not be null");
        Objects.requireNonNull(defaultLocation, "defaultLocation must not be null");
        Objects.requireNonNull(worlds, "worlds must not be null");
        worlds = Collections.unmodifiableMap(new LinkedHashMap<>(worlds));
    }

    public static MrtsConfig createDefault(String defaultOverworldName) {
        Map<String, WorldSyncConfig> defaultWorlds = new LinkedHashMap<>();
        defaultWorlds.put(defaultOverworldName, new WorldSyncConfig(true, GeoLocation.SEOUL_CITY_HALL));
        return new MrtsConfig(
                true,
                20,
                true,
                true,
                DEFAULT_TIMEZONE,
                GeoLocation.SEOUL_CITY_HALL,
                defaultWorlds
        );
    }

    public static boolean isValidTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return false;
        }
        if (timezone.equalsIgnoreCase("system")) {
            return true;
        }
        try {
            ZoneId.of(timezone);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public ZoneId resolveZoneId() {
        if (timezone.isBlank() || timezone.equalsIgnoreCase("system")) {
            return ZoneId.systemDefault();
        }
        try {
            return ZoneId.of(timezone);
        } catch (Exception ignored) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }

    public Optional<WorldSyncConfig> findWorldConfig(String worldName) {
        return Optional.ofNullable(worlds.get(worldName));
    }

    public boolean isWorldSynced(String worldName) {
        if (!enabled) {
            return false;
        }
        WorldSyncConfig worldConfig = worlds.get(worldName);
        return worldConfig != null && worldConfig.enabled();
    }

    public MrtsConfig withEnabled(boolean newEnabled) {
        return new MrtsConfig(
                newEnabled,
                updateIntervalTicks,
                syncMoonPhase,
                preventSleepSkip,
                timezone,
                defaultLocation,
                worlds
        );
    }

    public MrtsConfig withUpdateIntervalTicks(int newIntervalTicks) {
        return new MrtsConfig(
                enabled,
                newIntervalTicks,
                syncMoonPhase,
                preventSleepSkip,
                timezone,
                defaultLocation,
                worlds
        );
    }

    public MrtsConfig withSyncMoonPhase(boolean newSyncMoonPhase) {
        return new MrtsConfig(
                enabled,
                updateIntervalTicks,
                newSyncMoonPhase,
                preventSleepSkip,
                timezone,
                defaultLocation,
                worlds
        );
    }

    public MrtsConfig withPreventSleepSkip(boolean newPreventSleepSkip) {
        return new MrtsConfig(
                enabled,
                updateIntervalTicks,
                syncMoonPhase,
                newPreventSleepSkip,
                timezone,
                defaultLocation,
                worlds
        );
    }

    public MrtsConfig withTimezone(String newTimezone) {
        if (!isValidTimezone(newTimezone)) {
            throw new IllegalArgumentException("Invalid timezone: " + newTimezone);
        }
        return new MrtsConfig(
                enabled,
                updateIntervalTicks,
                syncMoonPhase,
                preventSleepSkip,
                newTimezone,
                defaultLocation,
                worlds
        );
    }

    public MrtsConfig withWorldLocation(String worldName, GeoLocation newLocation) {
        Map<String, WorldSyncConfig> updated = new LinkedHashMap<>(worlds);
        WorldSyncConfig existing = updated.get(worldName);
        boolean worldEnabled = existing == null || existing.enabled();
        updated.put(worldName, new WorldSyncConfig(worldEnabled, newLocation));
        return new MrtsConfig(
                enabled,
                updateIntervalTicks,
                syncMoonPhase,
                preventSleepSkip,
                timezone,
                defaultLocation,
                updated
        );
    }

    public MrtsConfig withWorldEnabled(String worldName, boolean worldEnabled) {
        Map<String, WorldSyncConfig> updated = new LinkedHashMap<>(worlds);
        WorldSyncConfig existing = updated.get(worldName);
        GeoLocation location = existing == null ? defaultLocation : existing.location();
        updated.put(worldName, new WorldSyncConfig(worldEnabled, location));
        return new MrtsConfig(
                enabled,
                updateIntervalTicks,
                syncMoonPhase,
                preventSleepSkip,
                timezone,
                defaultLocation,
                updated
        );
    }
}
