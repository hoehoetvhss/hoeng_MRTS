package com.hoeng.mrts.sync;

import com.hoeng.mrts.astronomy.SunTimeCalculator;
import com.hoeng.mrts.config.GeoLocation;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.config.WorldSyncConfig;
import com.hoeng.mrts.platform.WorldTimeAdapter;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TimeSyncServiceTest {
    @Test
    void syncsOnlyConfiguredOverworldByDefaultAndRestoresDaylightCycleOnDisable() {
        FakeWorldTimeAdapter adapter = new FakeWorldTimeAdapter(Set.of("world", "world_nether", "world_the_end"));
        MrtsConfig config = MrtsConfig.createDefault("world");
        Clock fixedClock = Clock.fixed(Instant.parse("2026-06-21T03:00:00Z"), ZoneOffset.UTC);

        TimeSyncService service = new TimeSyncService(config, new SunTimeCalculator(), adapter, fixedClock);
        service.syncAll();

        assertFalse(adapter.daylightCycles.get("world"));
        assertTrue(adapter.daylightCycles.get("world_nether"));
        assertTrue(adapter.daylightCycles.get("world_the_end"));
        assertTrue(adapter.fullTimes.get("world") > 0L);
        assertEquals(0L, adapter.fullTimes.get("world_nether"));

        service.restoreManagedWorlds();
        assertTrue(adapter.daylightCycles.get("world"));
    }

    @Test
    void multiWorldSyncUsesDistinctLocationsPerWorld() {
        FakeWorldTimeAdapter adapter = new FakeWorldTimeAdapter(Set.of("world", "world_ny"));
        Map<String, WorldSyncConfig> worlds = new LinkedHashMap<>();
        worlds.put("world", new WorldSyncConfig(true, GeoLocation.SEOUL_CITY_HALL));
        worlds.put("world_ny", new WorldSyncConfig(true, new GeoLocation(40.7128, -74.0060)));

        MrtsConfig config = new MrtsConfig(
                true,
                20,
                false,
                true,
                "UTC",
                GeoLocation.SEOUL_CITY_HALL,
                worlds
        );

        Clock fixedClock = Clock.fixed(Instant.parse("2026-06-21T03:00:00Z"), ZoneOffset.UTC);
        TimeSyncService service = new TimeSyncService(config, new SunTimeCalculator(), adapter, fixedClock);
        service.syncAll();

        long seoulDayTime = Math.floorMod(adapter.fullTimes.get("world"), 24000L);
        long newYorkDayTime = Math.floorMod(adapter.fullTimes.get("world_ny"), 24000L);

        assertNotEquals(seoulDayTime, newYorkDayTime);
        assertTrue(seoulDayTime >= 4000L && seoulDayTime <= 8000L);
        assertTrue(newYorkDayTime >= 14000L && newYorkDayTime <= 19000L);
    }

    private static final class FakeWorldTimeAdapter implements WorldTimeAdapter {
        private final Map<String, Long> fullTimes = new HashMap<>();
        private final Map<String, Boolean> daylightCycles = new HashMap<>();

        private FakeWorldTimeAdapter(Set<String> worldNames) {
            for (String name : worldNames) {
                fullTimes.put(name, 0L);
                daylightCycles.put(name, true);
            }
        }

        @Override
        public Set<String> getLoadedWorldNames() {
            return fullTimes.keySet();
        }

        @Override
        public long getFullTime(String worldName) {
            return fullTimes.getOrDefault(worldName, 0L);
        }

        @Override
        public void setFullTime(String worldName, long fullTime) {
            fullTimes.put(worldName, fullTime);
        }

        @Override
        public void setDaylightCycle(String worldName, boolean enabled) {
            daylightCycles.put(worldName, enabled);
        }
    }
}
