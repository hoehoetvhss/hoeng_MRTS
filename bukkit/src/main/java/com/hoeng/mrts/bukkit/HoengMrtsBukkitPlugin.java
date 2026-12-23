package com.hoeng.mrts.bukkit;

import com.hoeng.mrts.astronomy.SunTimeCalculator;
import com.hoeng.mrts.bukkit.command.MrtsCommand;
import com.hoeng.mrts.bukkit.gui.BukkitConfigGui;
import com.hoeng.mrts.bukkit.listener.SleepListener;
import com.hoeng.mrts.config.ConfigFileWatcher;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.sync.TimeSyncService;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.nio.file.Path;

public final class HoengMrtsBukkitPlugin extends JavaPlugin {
    private TimeSyncService syncService;
    private BukkitConfigGui configGui;
    private BukkitTask syncTask;
    private ConfigFileWatcher configWatcher;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        MrtsConfig config = BukkitConfigLoader.load(getConfig(), getLogger());
        this.syncService = new TimeSyncService(config, new SunTimeCalculator(), new BukkitWorldTimeAdapter());
        this.configGui = new BukkitConfigGui(this);

        getServer().getPluginManager().registerEvents(new SleepListener(syncService), this);
        getServer().getPluginManager().registerEvents(configGui, this);

        PluginCommand mrtsCommand = getCommand("mrts");
        if (mrtsCommand != null) {
            MrtsCommand executor = new MrtsCommand(this);
            mrtsCommand.setExecutor(executor);
            mrtsCommand.setTabCompleter(executor);
        }

        startSyncTask(config.updateIntervalTicks());
        startConfigWatcher();
        getLogger().info("hoeng_MRTS enabled.");
    }

    @Override
    public void onDisable() {
        stopConfigWatcher();
        stopSyncTask();
        if (syncService != null) {
            syncService.restoreManagedWorlds();
        }
        getLogger().info("hoeng_MRTS disabled.");
    }

    public TimeSyncService getSyncService() {
        return syncService;
    }

    public BukkitConfigGui getConfigGui() {
        return configGui;
    }

    public void reloadPluginConfig() {
        reloadConfig();
        MrtsConfig reloaded = BukkitConfigLoader.load(getConfig(), getLogger());
        syncService.updateConfig(reloaded);
        startSyncTask(reloaded.updateIntervalTicks());
    }

    public void applyAndSaveConfig(MrtsConfig updated) {
        if (configWatcher != null) {
            configWatcher.markSelfSave();
        }
        BukkitConfigLoader.save(getConfig(), updated);
        saveConfig();
        syncService.updateConfig(updated);
        startSyncTask(updated.updateIntervalTicks());
    }

    private void startConfigWatcher() {
        Path configPath = getDataFolder().toPath().resolve("config.yml");
        configWatcher = new ConfigFileWatcher(configPath, () ->
                getServer().getScheduler().runTask(this, () -> {
                    reloadPluginConfig();
                    getLogger().info("Detected config.yml change and automatically reloaded hoeng_MRTS settings.");
                })
        );
        try {
            configWatcher.start();
        } catch (IOException ex) {
            getLogger().warning("Failed to start config.yml watcher: " + ex.getMessage());
        }
    }

    private void stopConfigWatcher() {
        if (configWatcher != null) {
            configWatcher.close();
            configWatcher = null;
        }
    }

    private void startSyncTask(int intervalTicks) {
        stopSyncTask();
        syncTask = getServer().getScheduler().runTaskTimer(
                this,
                () -> syncService.syncAll(),
                0L,
                Math.max(1L, intervalTicks)
        );
    }

    private void stopSyncTask() {
        if (syncTask != null) {
            syncTask.cancel();
            syncTask = null;
        }
    }
}
