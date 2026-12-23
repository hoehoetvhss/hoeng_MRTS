package com.hoeng.mrts.fabric;

import com.hoeng.mrts.astronomy.SunTimeCalculator;
import com.hoeng.mrts.config.ConfigFileWatcher;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.sync.TimeSyncService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;

public final class HoengMrtsFabricMod implements ModInitializer {
    public static final String MOD_ID = "hoeng_mrts";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private FabricConfigManager configManager;
    private TimeSyncService syncService;
    private ConfigFileWatcher configWatcher;
    private int tickCounter;

    @Override
    public void onInitialize() {
        Path configPath = FabricLoader.getInstance().getConfigDir().resolve("hoeng_mrts.json");
        this.configManager = new FabricConfigManager(configPath, LOGGER);

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            MrtsConfig config = configManager.loadOrCreate();
            this.syncService = new TimeSyncService(
                    config,
                    new SunTimeCalculator(),
                    new FabricWorldTimeAdapter(server)
            );
            this.tickCounter = 0;
            this.syncService.syncAll();
            startConfigWatcher(server);
            LOGGER.info("hoeng_MRTS initialized for server.");
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            stopConfigWatcher();
            if (syncService != null) {
                syncService.restoreManagedWorlds();
                syncService = null;
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (syncService == null) {
                return;
            }
            MrtsConfig config = syncService.getConfig();
            if (!config.enabled()) {
                return;
            }
            tickCounter++;
            if (tickCounter >= config.updateIntervalTicks()) {
                tickCounter = 0;
                syncService.syncAll();
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                FabricMrtsCommand.register(dispatcher, this)
        );

        FabricSleepHandler.register(this);
    }

    public TimeSyncService getSyncService() {
        return syncService;
    }

    public void reloadConfig() {
        if (syncService == null) {
            return;
        }
        MrtsConfig reloaded = configManager.loadOrCreate();
        syncService.updateConfig(reloaded);
        tickCounter = 0;
    }

    public void applyAndSaveConfig(MrtsConfig updated) {
        if (configWatcher != null) {
            configWatcher.markSelfSave();
        }
        configManager.save(updated);
        if (syncService != null) {
            syncService.updateConfig(updated);
            tickCounter = 0;
        }
    }

    private void startConfigWatcher(MinecraftServer server) {
        stopConfigWatcher();
        configWatcher = new ConfigFileWatcher(configManager.getConfigPath(), () ->
                server.execute(() -> {
                    reloadConfig();
                    LOGGER.info("Detected hoeng_mrts.json change and automatically reloaded settings.");
                })
        );
        try {
            configWatcher.start();
        } catch (IOException ex) {
            LOGGER.warn("Failed to start hoeng_mrts.json watcher: {}", ex.getMessage());
        }
    }

    private void stopConfigWatcher() {
        if (configWatcher != null) {
            configWatcher.close();
            configWatcher = null;
        }
    }
}
