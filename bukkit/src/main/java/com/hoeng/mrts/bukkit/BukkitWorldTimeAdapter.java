package com.hoeng.mrts.bukkit;

import com.hoeng.mrts.platform.WorldTimeAdapter;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.Set;

public final class BukkitWorldTimeAdapter implements WorldTimeAdapter {
    private static final Object ADVANCE_TIME_RULE = resolveAdvanceTimeRule();
    private static final Method SET_GAME_RULE_METHOD = resolveSetGameRuleMethod();

    @Override
    public Set<String> getLoadedWorldNames() {
        Set<String> names = new LinkedHashSet<>();
        for (World world : Bukkit.getWorlds()) {
            names.add(world.getName());
        }
        return names;
    }

    @Override
    public long getFullTime(String worldName) {
        World world = Bukkit.getWorld(worldName);
        return world == null ? 0L : world.getFullTime();
    }

    @Override
    public void setFullTime(String worldName, long fullTime) {
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            world.setFullTime(fullTime);
        }
    }

    @Override
    public void setDaylightCycle(String worldName, boolean enabled) {
        World world = Bukkit.getWorld(worldName);
        if (world == null || ADVANCE_TIME_RULE == null || SET_GAME_RULE_METHOD == null) {
            return;
        }
        try {
            SET_GAME_RULE_METHOD.invoke(world, ADVANCE_TIME_RULE, enabled);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private static Object resolveAdvanceTimeRule() {
        Object fromPaper = readRuleField("org.bukkit.GameRules", "ADVANCE_TIME");
        if (fromPaper != null) {
            return fromPaper;
        }
        Object fromSpigot = readRuleField("org.bukkit.GameRule", "ADVANCE_TIME");
        if (fromSpigot != null) {
            return fromSpigot;
        }
        return readRuleField("org.bukkit.GameRule", "DO_DAYLIGHT_CYCLE");
    }

    private static Object readRuleField(String className, String fieldName) {
        try {
            Class<?> clazz = Class.forName(className);
            Field field = clazz.getField(fieldName);
            return field.get(null);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static Method resolveSetGameRuleMethod() {
        try {
            Class<?> gameRuleClass = Class.forName("org.bukkit.GameRule");
            return World.class.getMethod("setGameRule", gameRuleClass, Object.class);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }
}
