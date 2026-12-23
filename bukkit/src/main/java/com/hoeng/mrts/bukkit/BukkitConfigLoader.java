package com.hoeng.mrts.bukkit;

import com.hoeng.mrts.config.GeoLocation;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.config.WorldSyncConfig;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

public final class BukkitConfigLoader {
    private static final String DEFAULT_WORLD_NAME = "world";

    private BukkitConfigLoader() {
    }

    public static MrtsConfig load(FileConfiguration fileConfig, Logger logger) {
        boolean enabled = fileConfig.getBoolean("enabled", true);
        int updateIntervalTicks = Math.max(1, fileConfig.getInt("update-interval-ticks", 20));
        boolean syncMoonPhase = fileConfig.getBoolean("sync-moon-phase", true);
        boolean preventSleepSkip = fileConfig.getBoolean("prevent-sleep-skip", true);
        String timezone = fileConfig.getString("timezone");
        if (timezone == null) {
            timezone = fileConfig.getString("display-timezone", MrtsConfig.DEFAULT_TIMEZONE);
        }
        if (!MrtsConfig.isValidTimezone(timezone)) {
            logger.warning("Invalid timezone '" + timezone + "'. Using default: " + MrtsConfig.DEFAULT_TIMEZONE);
            timezone = MrtsConfig.DEFAULT_TIMEZONE;
        }

        GeoLocation defaultLocation = readLocation(
                fileConfig.getConfigurationSection("default-location"),
                GeoLocation.SEOUL_CITY_HALL,
                logger,
                "default-location"
        );

        Map<String, WorldSyncConfig> worlds = new LinkedHashMap<>();
        ConfigurationSection worldsSection = fileConfig.getConfigurationSection("worlds");
        if (worldsSection != null) {
            for (String worldName : worldsSection.getKeys(false)) {
                ConfigurationSection section = worldsSection.getConfigurationSection(worldName);
                if (section == null) {
                    continue;
                }
                boolean worldEnabled = section.getBoolean("enabled", true);
                GeoLocation worldLocation = readLocation(section, defaultLocation, logger, "worlds." + worldName);
                worlds.put(worldName, new WorldSyncConfig(worldEnabled, worldLocation));
            }
        }

        if (worlds.isEmpty()) {
            worlds.put(DEFAULT_WORLD_NAME, new WorldSyncConfig(true, defaultLocation));
        }

        return new MrtsConfig(
                enabled,
                updateIntervalTicks,
                syncMoonPhase,
                preventSleepSkip,
                timezone,
                defaultLocation,
                worlds
        );
    }

    public static void save(FileConfiguration fileConfig, MrtsConfig config) {
        fileConfig.set("enabled", config.enabled());
        fileConfig.set("update-interval-ticks", config.updateIntervalTicks());
        fileConfig.set("sync-moon-phase", config.syncMoonPhase());
        fileConfig.set("prevent-sleep-skip", config.preventSleepSkip());
        fileConfig.set("timezone", config.timezone());
        fileConfig.set("display-timezone", null);

        fileConfig.set("default-location.latitude", config.defaultLocation().latitude());
        fileConfig.set("default-location.longitude", config.defaultLocation().longitude());
        fileConfig.set("default-location.elevation", config.defaultLocation().elevation());

        fileConfig.set("worlds", null);
        for (Map.Entry<String, WorldSyncConfig> entry : config.worlds().entrySet()) {
            String base = "worlds." + entry.getKey();
            WorldSyncConfig worldConfig = entry.getValue();
            fileConfig.set(base + ".enabled", worldConfig.enabled());
            if (!worldConfig.location().equals(config.defaultLocation())) {
                fileConfig.set(base + ".latitude", worldConfig.location().latitude());
                fileConfig.set(base + ".longitude", worldConfig.location().longitude());
                fileConfig.set(base + ".elevation", worldConfig.location().elevation());
            }
        }
    }

    private static GeoLocation readLocation(
            ConfigurationSection section,
            GeoLocation fallback,
            Logger logger,
            String pathLabel
    ) {
        if (section == null) {
            return fallback;
        }
        double lat = section.getDouble("latitude", fallback.latitude());
        double lon = section.getDouble("longitude", fallback.longitude());
        double elevation = section.getDouble("elevation", fallback.elevation());
        try {
            return new GeoLocation(lat, lon, elevation);
        } catch (IllegalArgumentException ex) {
            logger.warning("Invalid coordinates at '" + pathLabel + "': " + ex.getMessage() + ". Using fallback.");
            return fallback;
        }
    }
}
