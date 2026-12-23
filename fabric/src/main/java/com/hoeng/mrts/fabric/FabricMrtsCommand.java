package com.hoeng.mrts.fabric;

import com.hoeng.mrts.astronomy.SunCalculationResult;
import com.hoeng.mrts.config.GeoLocation;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.sync.TimeSyncService;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.time.ZoneId;
import java.util.Optional;

public final class FabricMrtsCommand {
    private FabricMrtsCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, HoengMrtsFabricMod mod) {
        dispatcher.register(Commands.literal("mrts")
                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                .then(Commands.literal("gui")
                        .executes(ctx -> executeGui(ctx, mod, resolveDefaultWorld(ctx)))
                        .then(Commands.argument("world", StringArgumentType.greedyString())
                                .executes(ctx -> executeGui(ctx, mod, StringArgumentType.getString(ctx, "world")))))
                .then(Commands.literal("status")
                        .executes(ctx -> executeStatus(ctx, mod, resolveDefaultWorld(ctx)))
                        .then(Commands.argument("world", StringArgumentType.greedyString())
                                .executes(ctx -> executeStatus(ctx, mod, StringArgumentType.getString(ctx, "world")))))
                .then(Commands.literal("set")
                        .then(Commands.argument("latitude", DoubleArgumentType.doubleArg(-90.0, 90.0))
                                .then(Commands.argument("longitude", DoubleArgumentType.doubleArg(-180.0, 180.0))
                                        .executes(ctx -> executeSet(
                                                ctx,
                                                mod,
                                                DoubleArgumentType.getDouble(ctx, "latitude"),
                                                DoubleArgumentType.getDouble(ctx, "longitude"),
                                                resolveDefaultWorld(ctx)
                                        ))
                                        .then(Commands.argument("world", StringArgumentType.greedyString())
                                                .executes(ctx -> executeSet(
                                                        ctx,
                                                        mod,
                                                        DoubleArgumentType.getDouble(ctx, "latitude"),
                                                        DoubleArgumentType.getDouble(ctx, "longitude"),
                                                        StringArgumentType.getString(ctx, "world")
                                                ))))))
                .then(Commands.literal("timezone")
                        .then(Commands.argument("timezone", StringArgumentType.greedyString())
                                .executes(ctx -> executeTimezone(ctx, mod, StringArgumentType.getString(ctx, "timezone")))))
                .then(Commands.literal("interval")
                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1))
                                .executes(ctx -> executeInterval(ctx, mod, IntegerArgumentType.getInteger(ctx, "ticks")))))
                .then(Commands.literal("moon")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(ctx -> executeMoon(ctx, mod, BoolArgumentType.getBool(ctx, "enabled")))))
                .then(Commands.literal("sleep")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(ctx -> executeSleep(ctx, mod, BoolArgumentType.getBool(ctx, "enabled")))))
                .then(Commands.literal("reload")
                        .executes(ctx -> executeReload(ctx, mod)))
                .then(Commands.literal("toggle")
                        .executes(ctx -> executeToggle(ctx, mod)))
        );
    }

    private static int executeGui(CommandContext<CommandSourceStack> ctx, HoengMrtsFabricMod mod, String worldName) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] GUI는 인게임 플레이어만 열 수 있습니다."));
            return 0;
        }
        FabricConfigGui.open(player, mod, worldName);
        return 1;
    }

    private static int executeStatus(CommandContext<CommandSourceStack> ctx, HoengMrtsFabricMod mod, String worldName) {
        TimeSyncService syncService = mod.getSyncService();
        if (syncService == null) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] 동기화 서비스가 초기화되지 않았습니다."));
            return 0;
        }

        Optional<TimeSyncService.WorldStatus> statusOpt = syncService.getWorldStatus(worldName);
        if (statusOpt.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] '" + worldName + "' 월드는 동기화 설정에 등록되어 있지 않습니다."));
            return 0;
        }

        TimeSyncService.WorldStatus status = statusOpt.get();
        SunCalculationResult calc = status.calculation();
        ZoneId zone = status.displayZone();

        ctx.getSource().sendSuccess(() -> Component.literal(
                "§6=== hoeng_MRTS 상태 (" + status.worldName() + ") ===\n"
                        + "§7활성화: §f" + (status.active() ? "§aON" : "§cOFF")
                        + " §7| 타임존: §f" + syncService.getConfig().timezone() + "\n"
                        + String.format("§7좌표: §f%.4f, %.4f (고도 %.1fm)\n",
                        status.location().latitude(), status.location().longitude(), status.location().elevation())
                        + "§7일출: §f" + TimeSyncService.formatInstant(calc.sunrise(), zone)
                        + " §7| 남중: §f" + TimeSyncService.formatInstant(calc.noon(), zone)
                        + " §7| 일몰: §f" + TimeSyncService.formatInstant(calc.sunset(), zone) + "\n"
                        + "§7현재 틱: §f" + calc.dayTime()
                        + " §7| 달 위상: §f" + calc.moonPhase()
                        + " §7| 극지 상태: §f" + calc.polarState().name()
        ), false);
        return 1;
    }

    private static int executeSet(
            CommandContext<CommandSourceStack> ctx,
            HoengMrtsFabricMod mod,
            double latitude,
            double longitude,
            String worldName
    ) {
        TimeSyncService syncService = mod.getSyncService();
        if (syncService == null) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] 동기화 서비스가 초기화되지 않았습니다."));
            return 0;
        }

        GeoLocation newLocation = new GeoLocation(latitude, longitude);
        MrtsConfig updated = syncService.getConfig().withWorldLocation(worldName, newLocation);
        mod.applyAndSaveConfig(updated);

        ctx.getSource().sendSuccess(() -> Component.literal(
                String.format("§a[hoeng_MRTS] §f'%s' 월드의 좌표가 (%.4f, %.4f)로 설정되었습니다.",
                        worldName, latitude, longitude)
        ), true);
        return 1;
    }

    private static int executeTimezone(CommandContext<CommandSourceStack> ctx, HoengMrtsFabricMod mod, String timezone) {
        TimeSyncService syncService = mod.getSyncService();
        if (syncService == null) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] 동기화 서비스가 초기화되지 않았습니다."));
            return 0;
        }
        if (!MrtsConfig.isValidTimezone(timezone)) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] 유효하지 않은 타임존입니다: " + timezone));
            return 0;
        }
        MrtsConfig updated = syncService.getConfig().withTimezone(timezone);
        mod.applyAndSaveConfig(updated);
        ctx.getSource().sendSuccess(() -> Component.literal("§a[hoeng_MRTS] §f타임존이 '" + timezone + "'로 변경되었습니다."), true);
        return 1;
    }

    private static int executeInterval(CommandContext<CommandSourceStack> ctx, HoengMrtsFabricMod mod, int ticks) {
        TimeSyncService syncService = mod.getSyncService();
        if (syncService == null) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] 동기화 서비스가 초기화되지 않았습니다."));
            return 0;
        }
        MrtsConfig updated = syncService.getConfig().withUpdateIntervalTicks(ticks);
        mod.applyAndSaveConfig(updated);
        ctx.getSource().sendSuccess(() -> Component.literal("§a[hoeng_MRTS] §f동기화 주기가 " + ticks + " ticks로 변경되었습니다."), true);
        return 1;
    }

    private static int executeMoon(CommandContext<CommandSourceStack> ctx, HoengMrtsFabricMod mod, boolean enabled) {
        TimeSyncService syncService = mod.getSyncService();
        if (syncService == null) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] 동기화 서비스가 초기화되지 않았습니다."));
            return 0;
        }
        MrtsConfig updated = syncService.getConfig().withSyncMoonPhase(enabled);
        mod.applyAndSaveConfig(updated);
        ctx.getSource().sendSuccess(() -> Component.literal("§a[hoeng_MRTS] §f달의 위상 동기화가 " + (enabled ? "§aON" : "§cOFF") + "§f로 설정되었습니다."), true);
        return 1;
    }

    private static int executeSleep(CommandContext<CommandSourceStack> ctx, HoengMrtsFabricMod mod, boolean enabled) {
        TimeSyncService syncService = mod.getSyncService();
        if (syncService == null) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] 동기화 서비스가 초기화되지 않았습니다."));
            return 0;
        }
        MrtsConfig updated = syncService.getConfig().withPreventSleepSkip(enabled);
        mod.applyAndSaveConfig(updated);
        ctx.getSource().sendSuccess(() -> Component.literal("§a[hoeng_MRTS] §f침대 밤 스킵 차단이 " + (enabled ? "§aON" : "§cOFF") + "§f로 설정되었습니다."), true);
        return 1;
    }

    private static int executeReload(CommandContext<CommandSourceStack> ctx, HoengMrtsFabricMod mod) {
        mod.reloadConfig();
        ctx.getSource().sendSuccess(() -> Component.literal("§a[hoeng_MRTS] §f설정을 다시 불러왔습니다."), true);
        return 1;
    }

    private static int executeToggle(CommandContext<CommandSourceStack> ctx, HoengMrtsFabricMod mod) {
        TimeSyncService syncService = mod.getSyncService();
        if (syncService == null) {
            ctx.getSource().sendFailure(Component.literal("[hoeng_MRTS] 동기화 서비스가 초기화되지 않았습니다."));
            return 0;
        }
        MrtsConfig current = syncService.getConfig();
        MrtsConfig updated = current.withEnabled(!current.enabled());
        mod.applyAndSaveConfig(updated);

        ctx.getSource().sendSuccess(() -> Component.literal(
                "§a[hoeng_MRTS] §f실시간 시간 동기화가 " + (updated.enabled() ? "§a활성화" : "§c비활성화") + "§f되었습니다."
        ), true);
        return 1;
    }

    private static String resolveDefaultWorld(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getLevel().dimension().identifier().toString();
    }
}
