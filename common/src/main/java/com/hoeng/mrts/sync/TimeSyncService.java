package com.hoeng.mrts.sync;

import com.hoeng.mrts.astronomy.SunCalculationResult;
import com.hoeng.mrts.astronomy.SunTimeCalculator;
import com.hoeng.mrts.config.GeoLocation;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.config.WorldSyncConfig;
import com.hoeng.mrts.platform.WorldTimeAdapter;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class TimeSyncService {
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final SunTimeCalculator calculator;
    private final WorldTimeAdapter adapter;
    private final Clock clock;
    private final Set<String> managedWorlds = ConcurrentHashMap.newKeySet();
    private volatile MrtsConfig config;

    public TimeSyncService(MrtsConfig config, SunTimeCalculator calculator, WorldTimeAdapter adapter, Clock clock) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.calculator = Objects.requireNonNull(calculator, "calculator must not be null");
        this.adapter = Objects.requireNonNull(adapter, "adapter must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public TimeSyncService(MrtsConfig config, SunTimeCalculator calculator, WorldTimeAdapter adapter) {
        this(config, calculator, adapter, Clock.systemUTC());
    }

    public MrtsConfig getConfig() {
        return config;
    }

    public void updateConfig(MrtsConfig newConfig) {
        MrtsConfig previous = this.config;
        this.config = Objects.requireNonNull(newConfig, "newConfig must not be null");
        calculator.clearCache();

        if (!newConfig.enabled()) {
            restoreManagedWorlds();
            return;
        }

        for (String worldName : Set.copyOf(managedWorlds)) {
            if (!newConfig.isWorldSynced(worldName)) {
                adapter.setDaylightCycle(worldName, true);
                managedWorlds.remove(worldName);
            }
        }

        if (previous.enabled() != newConfig.enabled() || !previous.worlds().equals(newConfig.worlds())) {
            syncAll();
        }
    }

    public void syncAll() {
        MrtsConfig currentConfig = this.config;
        if (!currentConfig.enabled()) {
            return;
        }
        Instant now = clock.instant();
        ZoneId zoneId = currentConfig.resolveZoneId();
        for (String worldName : adapter.getLoadedWorldNames()) {
            Optional<WorldSyncConfig> worldConfig = currentConfig.findWorldConfig(worldName);
            if (worldConfig.isEmpty() || !worldConfig.get().enabled()) {
                continue;
            }
            if (managedWorlds.add(worldName)) {
                adapter.setDaylightCycle(worldName, false);
            }
            SunCalculationResult result = calculator.calculate(worldConfig.get().location(), now, zoneId);
            long currentFullTime = adapter.getFullTime(worldName);
            long targetFullTime = result.computeFullTime(currentFullTime, currentConfig.syncMoonPhase());
            adapter.setFullTime(worldName, targetFullTime);
        }
    }

    public void restoreManagedWorlds() {
        for (String worldName : Set.copyOf(managedWorlds)) {
            adapter.setDaylightCycle(worldName, true);
            managedWorlds.remove(worldName);
        }
    }

    public Optional<WorldStatus> getWorldStatus(String worldName) {
        MrtsConfig currentConfig = this.config;
        Optional<WorldSyncConfig> worldConfig = currentConfig.findWorldConfig(worldName);
        if (worldConfig.isEmpty()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        ZoneId zoneId = currentConfig.resolveZoneId();
        GeoLocation location = worldConfig.get().location();
        SunCalculationResult result = calculator.calculate(location, now, zoneId);
        return Optional.of(new WorldStatus(
                worldName,
                currentConfig.enabled() && worldConfig.get().enabled(),
                location,
                now,
                zoneId,
                result
        ));
    }

    public static String formatInstant(Optional<Instant> instant, ZoneId zoneId) {
        return instant.map(value -> TIME_FORMATTER.format(value.atZone(zoneId))).orElse("N/A");
    }

    public record WorldStatus(
            String worldName,
            boolean active,
            GeoLocation location,
            Instant timestamp,
            ZoneId displayZone,
            SunCalculationResult calculation
    ) {
    }
}
