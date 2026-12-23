package com.hoeng.mrts.bukkit.listener;

import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.sync.TimeSyncService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.world.TimeSkipEvent;

import java.lang.reflect.Method;

public final class SleepListener implements Listener {
    private static final Method GET_SKIP_REASON_METHOD = resolveGetSkipReasonMethod();

    private final TimeSyncService syncService;

    public SleepListener(TimeSyncService syncService) {
        this.syncService = syncService;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerBedEnter(PlayerBedEnterEvent event) {
        MrtsConfig config = syncService.getConfig();
        if (!config.preventSleepSkip()) {
            return;
        }
        String worldName = event.getBed().getWorld().getName();
        if (!config.isWorldSynced(worldName)) {
            return;
        }
        Player player = event.getPlayer();
        player.setRespawnLocation(event.getBed().getLocation(), false);
        event.setCancelled(true);
        player.sendMessage("§e[hoeng_MRTS] §f리스폰 위치가 설정되었습니다. 실시간 동기화 월드에서는 밤 스킵이 비활성화되어 있습니다.");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTimeSkip(TimeSkipEvent event) {
        if (!isNightSkip(event)) {
            return;
        }
        MrtsConfig config = syncService.getConfig();
        if (!config.preventSleepSkip()) {
            return;
        }
        if (config.isWorldSynced(event.getWorld().getName())) {
            event.setCancelled(true);
        }
    }

    private static boolean isNightSkip(TimeSkipEvent event) {
        if (GET_SKIP_REASON_METHOD == null) {
            return false;
        }
        try {
            Object reason = GET_SKIP_REASON_METHOD.invoke(event);
            return "NIGHT_SKIP".equals(String.valueOf(reason));
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private static Method resolveGetSkipReasonMethod() {
        try {
            return TimeSkipEvent.class.getMethod("getSkipReason");
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }
}
