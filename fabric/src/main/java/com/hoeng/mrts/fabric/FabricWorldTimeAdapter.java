package com.hoeng.mrts.fabric;

import com.hoeng.mrts.platform.WorldTimeAdapter;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

public final class FabricWorldTimeAdapter implements WorldTimeAdapter {
    private final MinecraftServer server;

    public FabricWorldTimeAdapter(MinecraftServer server) {
        this.server = server;
    }

    @Override
    public Set<String> getLoadedWorldNames() {
        Set<String> names = new LinkedHashSet<>();
        for (ServerLevel level : server.getAllLevels()) {
            names.add(level.dimension().identifier().toString());
        }
        return names;
    }

    @Override
    public long getFullTime(String worldName) {
        ServerLevel level = findLevel(worldName);
        if (level == null) {
            return 0L;
        }
        Optional<Holder<WorldClock>> clock = level.dimensionType().defaultClock();
        return clock.map(holder -> level.clockManager().getInstance(holder).totalTicks()).orElse(0L);
    }

    @Override
    public void setFullTime(String worldName, long fullTime) {
        ServerLevel level = findLevel(worldName);
        if (level == null) {
            return;
        }
        level.dimensionType().defaultClock()
                .ifPresent(clock -> level.clockManager().setTotalTicks(clock, fullTime));
    }

    @Override
    public void setDaylightCycle(String worldName, boolean enabled) {
        ServerLevel level = findLevel(worldName);
        if (level == null) {
            return;
        }
        level.dimensionType().defaultClock()
                .ifPresent(clock -> level.clockManager().setPaused(clock, !enabled));
        level.getGameRules().set(GameRules.ADVANCE_TIME, enabled, server);
    }

    private ServerLevel findLevel(String worldName) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().identifier().toString().equals(worldName)) {
                return level;
            }
        }
        return null;
    }
}
