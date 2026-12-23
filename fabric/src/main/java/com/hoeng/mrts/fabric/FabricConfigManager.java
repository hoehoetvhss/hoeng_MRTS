package com.hoeng.mrts.fabric;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hoeng.mrts.config.GeoLocation;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.config.WorldSyncConfig;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FabricConfigManager {
    private static final String DEFAULT_WORLD_ID = "minecraft:overworld";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path configPath;
    private final Logger logger;

    public FabricConfigManager(Path configPath, Logger logger) {
        this.configPath = configPath;
        this.logger = logger;
    }

    public Path getConfigPath() {
        return configPath;
    }

    public MrtsConfig loadOrCreate() {
        if (!Files.exists(configPath)) {
            MrtsConfig defaults = MrtsConfig.createDefault(DEFAULT_WORLD_ID);
            save(defaults);
            return defaults;
        }

        try (Reader reader = Files.newBufferedReader(configPath, StandardCharsets.UTF_8)) {
            ConfigDto dto = GSON.fromJson(reader, ConfigDto.class);
            if (dto == null) {
                MrtsConfig defaults = MrtsConfig.createDefault(DEFAULT_WORLD_ID);
                save(defaults);
                return defaults;
            }
            return toDomain(dto);
        } catch (Exception ex) {
            logger.warn("Failed to load config at {}, using defaults: {}", configPath, ex.getMessage());
            return MrtsConfig.createDefault(DEFAULT_WORLD_ID);
        }
    }

    public void save(MrtsConfig config) {
        try {
            Path parent = configPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(configPath, StandardCharsets.UTF_8)) {
                GSON.toJson(toDto(config), writer);
            }
        } catch (IOException ex) {
            logger.error("Failed to save config to {}", configPath, ex);
        }
    }

    private MrtsConfig toDomain(ConfigDto dto) {
        boolean enabled = dto.enabled == null || dto.enabled;
        int interval = dto.updateIntervalTicks == null ? 20 : Math.max(1, dto.updateIntervalTicks);
        boolean syncMoonPhase = dto.syncMoonPhase == null || dto.syncMoonPhase;
        boolean preventSleepSkip = dto.preventSleepSkip == null || dto.preventSleepSkip;
        String timezone = dto.timezone != null ? dto.timezone : dto.displayTimezone;
        if (!MrtsConfig.isValidTimezone(timezone)) {
            timezone = MrtsConfig.DEFAULT_TIMEZONE;
        }

        GeoLocation defaultLocation = parseLocation(dto.defaultLocation, GeoLocation.SEOUL_CITY_HALL, "defaultLocation");

        Map<String, WorldSyncConfig> worlds = new LinkedHashMap<>();
        if (dto.worlds != null) {
            for (Map.Entry<String, WorldDto> entry : dto.worlds.entrySet()) {
                WorldDto worldDto = entry.getValue();
                if (worldDto == null) {
                    continue;
                }
                boolean worldEnabled = worldDto.enabled == null || worldDto.enabled;
                GeoLocation location = parseWorldLocation(worldDto, defaultLocation, "worlds." + entry.getKey());
                worlds.put(entry.getKey(), new WorldSyncConfig(worldEnabled, location));
            }
        }

        if (worlds.isEmpty()) {
            worlds.put(DEFAULT_WORLD_ID, new WorldSyncConfig(true, defaultLocation));
        }

        return new MrtsConfig(
                enabled,
                interval,
                syncMoonPhase,
                preventSleepSkip,
                timezone,
                defaultLocation,
                worlds
        );
    }

    private GeoLocation parseLocation(LocationDto dto, GeoLocation fallback, String label) {
        if (dto == null) {
            return fallback;
        }
        double lat = dto.latitude == null ? fallback.latitude() : dto.latitude;
        double lon = dto.longitude == null ? fallback.longitude() : dto.longitude;
        double elevation = dto.elevation == null ? fallback.elevation() : dto.elevation;
        try {
            return new GeoLocation(lat, lon, elevation);
        } catch (IllegalArgumentException ex) {
            logger.warn("Invalid coordinates at {}: {}. Using fallback.", label, ex.getMessage());
            return fallback;
        }
    }

    private GeoLocation parseWorldLocation(WorldDto dto, GeoLocation fallback, String label) {
        double lat = dto.latitude == null ? fallback.latitude() : dto.latitude;
        double lon = dto.longitude == null ? fallback.longitude() : dto.longitude;
        double elevation = dto.elevation == null ? fallback.elevation() : dto.elevation;
        try {
            return new GeoLocation(lat, lon, elevation);
        } catch (IllegalArgumentException ex) {
            logger.warn("Invalid coordinates at {}: {}. Using fallback.", label, ex.getMessage());
            return fallback;
        }
    }

    private ConfigDto toDto(MrtsConfig config) {
        ConfigDto dto = new ConfigDto();
        dto.enabled = config.enabled();
        dto.updateIntervalTicks = config.updateIntervalTicks();
        dto.syncMoonPhase = config.syncMoonPhase();
        dto.preventSleepSkip = config.preventSleepSkip();
        dto.timezone = config.timezone();

        LocationDto defaultLoc = new LocationDto();
        defaultLoc.latitude = config.defaultLocation().latitude();
        defaultLoc.longitude = config.defaultLocation().longitude();
        defaultLoc.elevation = config.defaultLocation().elevation();
        dto.defaultLocation = defaultLoc;

        Map<String, WorldDto> worldMap = new LinkedHashMap<>();
        for (Map.Entry<String, WorldSyncConfig> entry : config.worlds().entrySet()) {
            WorldDto worldDto = new WorldDto();
            worldDto.enabled = entry.getValue().enabled();
            if (!entry.getValue().location().equals(config.defaultLocation())) {
                worldDto.latitude = entry.getValue().location().latitude();
                worldDto.longitude = entry.getValue().location().longitude();
                worldDto.elevation = entry.getValue().location().elevation();
            }
            worldMap.put(entry.getKey(), worldDto);
        }
        dto.worlds = worldMap;
        return dto;
    }

    private static final class ConfigDto {
        Boolean enabled;
        Integer updateIntervalTicks;
        Boolean syncMoonPhase;
        Boolean preventSleepSkip;
        String timezone;
        String displayTimezone;
        LocationDto defaultLocation;
        Map<String, WorldDto> worlds;
    }

    private static final class LocationDto {
        Double latitude;
        Double longitude;
        Double elevation;
    }

    private static final class WorldDto {
        Boolean enabled;
        Double latitude;
        Double longitude;
        Double elevation;
    }
}
