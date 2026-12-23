package com.hoeng.mrts.fabric;

import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.sync.TimeSyncService;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelData;

public final class FabricSleepHandler {
    private FabricSleepHandler() {
    }

    public static void register(HoengMrtsFabricMod mod) {
        EntitySleepEvents.ALLOW_SLEEPING.register((player, sleepingPos) -> {
            TimeSyncService syncService = mod.getSyncService();
            if (syncService == null) {
                return null;
            }
            MrtsConfig config = syncService.getConfig();
            if (!config.preventSleepSkip()) {
                return null;
            }
            if (!(player instanceof ServerPlayer serverPlayer)) {
                return null;
            }
            String worldName = serverPlayer.level().dimension().identifier().toString();
            if (!config.isWorldSynced(worldName)) {
                return null;
            }

            serverPlayer.setRespawnPosition(
                    new ServerPlayer.RespawnConfig(
                            new LevelData.RespawnData(
                                    GlobalPos.of(serverPlayer.level().dimension(), sleepingPos),
                                    serverPlayer.getYRot(),
                                    0.0F
                            ),
                            false
                    ),
                    true
            );
            serverPlayer.sendOverlayMessage(
                    Component.literal("§e[hoeng_MRTS] §f리스폰 위치가 설정되었습니다. 실시간 동기화 월드에서는 밤 스킵이 비활성화되어 있습니다.")
            );
            return Player.BedSleepingProblem.OTHER_PROBLEM;
        });
    }
}
