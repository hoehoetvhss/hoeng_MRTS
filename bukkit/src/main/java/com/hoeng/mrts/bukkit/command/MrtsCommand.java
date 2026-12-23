package com.hoeng.mrts.bukkit.command;

import com.hoeng.mrts.astronomy.SunCalculationResult;
import com.hoeng.mrts.bukkit.HoengMrtsBukkitPlugin;
import com.hoeng.mrts.config.GeoLocation;
import com.hoeng.mrts.config.LocationPreset;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.sync.TimeSyncService;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class MrtsCommand implements CommandExecutor, TabCompleter {
    private final HoengMrtsBukkitPlugin plugin;

    public MrtsCommand(HoengMrtsBukkitPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        return switch (args[0].toLowerCase()) {
            case "status" -> handleStatus(sender, args);
            case "gui" -> handleGui(sender, args);
            case "set" -> handleSet(sender, args);
            case "timezone" -> handleTimezone(sender, args);
            case "interval" -> handleInterval(sender, args);
            case "moon" -> handleMoon(sender, args);
            case "sleep" -> handleSleep(sender, args);
            case "reload" -> handleReload(sender);
            case "toggle" -> handleToggle(sender);
            default -> {
                sendUsage(sender);
                yield true;
            }
        };
    }

    private boolean handleGui(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§c[hoeng_MRTS] §fGUI는 인게임 플레이어만 열 수 있습니다.");
            return true;
        }
        String worldName = resolveTargetWorld(sender, args, 1);
        plugin.getConfigGui().open(player, worldName);
        return true;
    }

    private boolean handleStatus(CommandSender sender, String[] args) {
        String worldName = resolveTargetWorld(sender, args, 1);
        Optional<TimeSyncService.WorldStatus> statusOpt = plugin.getSyncService().getWorldStatus(worldName);
        if (statusOpt.isEmpty()) {
            sender.sendMessage("§c[hoeng_MRTS] §f'" + worldName + "' 월드는 동기화 설정에 등록되어 있지 않습니다.");
            return true;
        }

        TimeSyncService.WorldStatus status = statusOpt.get();
        SunCalculationResult calc = status.calculation();
        ZoneId zone = status.displayZone();

        sender.sendMessage("§6=== hoeng_MRTS 상태 (" + status.worldName() + ") ===");
        sender.sendMessage("§7활성화: §f" + (status.active() ? "§aON" : "§cOFF")
                + " §7| 타임존: §f" + plugin.getSyncService().getConfig().timezone());
        sender.sendMessage(String.format("§7좌표: §f%.4f, %.4f (고도 %.1fm)",
                status.location().latitude(), status.location().longitude(), status.location().elevation()));
        sender.sendMessage("§7일출: §f" + TimeSyncService.formatInstant(calc.sunrise(), zone)
                + " §7| 남중: §f" + TimeSyncService.formatInstant(calc.noon(), zone)
                + " §7| 일몰: §f" + TimeSyncService.formatInstant(calc.sunset(), zone));
        sender.sendMessage("§7현재 틱: §f" + calc.dayTime()
                + " §7| 달 위상: §f" + calc.moonPhase()
                + " §7| 극지 상태: §f" + calc.polarState().name());
        return true;
    }

    private boolean handleSet(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("§c[hoeng_MRTS] §f사용법: /mrts set <위도> <경도> [월드명]");
            return true;
        }

        double lat;
        double lon;
        try {
            lat = Double.parseDouble(args[1]);
            lon = Double.parseDouble(args[2]);
        } catch (NumberFormatException ex) {
            sender.sendMessage("§c[hoeng_MRTS] §f위도와 경도는 숫자로 입력해야 합니다.");
            return true;
        }

        GeoLocation newLocation;
        try {
            newLocation = new GeoLocation(lat, lon);
        } catch (IllegalArgumentException ex) {
            sender.sendMessage("§c[hoeng_MRTS] §f" + ex.getMessage());
            return true;
        }

        String worldName = resolveTargetWorld(sender, args, 3);
        MrtsConfig updated = plugin.getSyncService().getConfig().withWorldLocation(worldName, newLocation);
        plugin.applyAndSaveConfig(updated);
        sender.sendMessage(String.format("§a[hoeng_MRTS] §f'%s' 월드의 좌표가 (%.4f, %.4f)로 설정되었습니다.",
                worldName, lat, lon));
        return true;
    }

    private boolean handleTimezone(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§c[hoeng_MRTS] §f사용법: /mrts timezone <IANA 타임존|system> (예: Asia/Seoul)");
            return true;
        }
        String timezone = args[1];
        if (!MrtsConfig.isValidTimezone(timezone)) {
            sender.sendMessage("§c[hoeng_MRTS] §f유효하지 않은 타임존입니다: " + timezone);
            return true;
        }
        MrtsConfig updated = plugin.getSyncService().getConfig().withTimezone(timezone);
        plugin.applyAndSaveConfig(updated);
        sender.sendMessage("§a[hoeng_MRTS] §f타임존이 '" + timezone + "'로 변경되었습니다.");
        return true;
    }

    private boolean handleInterval(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§c[hoeng_MRTS] §f사용법: /mrts interval <틱 수 (1 이상)>");
            return true;
        }
        int ticks;
        try {
            ticks = Integer.parseInt(args[1]);
        } catch (NumberFormatException ex) {
            sender.sendMessage("§c[hoeng_MRTS] §f정수를 입력해야 합니다.");
            return true;
        }
        if (ticks < 1) {
            sender.sendMessage("§c[hoeng_MRTS] §f동기화 주기는 1 tick 이상이어야 합니다.");
            return true;
        }
        MrtsConfig updated = plugin.getSyncService().getConfig().withUpdateIntervalTicks(ticks);
        plugin.applyAndSaveConfig(updated);
        sender.sendMessage("§a[hoeng_MRTS] §f동기화 주기가 " + ticks + " ticks로 변경되었습니다.");
        return true;
    }

    private boolean handleMoon(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§c[hoeng_MRTS] §f사용법: /mrts moon <on|off>");
            return true;
        }
        boolean enabled = args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("true");
        MrtsConfig updated = plugin.getSyncService().getConfig().withSyncMoonPhase(enabled);
        plugin.applyAndSaveConfig(updated);
        sender.sendMessage("§a[hoeng_MRTS] §f달의 위상 동기화가 " + (enabled ? "§aON" : "§cOFF") + "§f로 설정되었습니다.");
        return true;
    }

    private boolean handleSleep(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§c[hoeng_MRTS] §f사용법: /mrts sleep <on|off>");
            return true;
        }
        boolean enabled = args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("true");
        MrtsConfig updated = plugin.getSyncService().getConfig().withPreventSleepSkip(enabled);
        plugin.applyAndSaveConfig(updated);
        sender.sendMessage("§a[hoeng_MRTS] §f침대 밤 스킵 차단이 " + (enabled ? "§aON" : "§cOFF") + "§f로 설정되었습니다.");
        return true;
    }

    private boolean handleReload(CommandSender sender) {
        plugin.reloadPluginConfig();
        sender.sendMessage("§a[hoeng_MRTS] §f설정을 다시 불러왔습니다.");
        return true;
    }

    private boolean handleToggle(CommandSender sender) {
        MrtsConfig current = plugin.getSyncService().getConfig();
        MrtsConfig updated = current.withEnabled(!current.enabled());
        plugin.applyAndSaveConfig(updated);
        sender.sendMessage("§a[hoeng_MRTS] §f실시간 시간 동기화가 " + (updated.enabled() ? "§a활성화" : "§c비활성화") + "§f되었습니다.");
        return true;
    }

    private String resolveTargetWorld(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            return args[index];
        }
        if (sender instanceof Player player) {
            return player.getWorld().getName();
        }
        List<World> worlds = Bukkit.getWorlds();
        return worlds.isEmpty() ? "world" : worlds.getFirst().getName();
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage("§6[hoeng_MRTS] §f명령어 안내:");
        sender.sendMessage("§7/mrts gui [월드] §f- 인게임 실시간 설정 GUI 열기");
        sender.sendMessage("§7/mrts status [월드] §f- 현재 태양 동기화 상태 확인");
        sender.sendMessage("§7/mrts set <위도> <경도> [월드] §f- 월드 위도/경도 설정");
        sender.sendMessage("§7/mrts timezone <IANA|system> §f- 타임존 설정 (예: Asia/Seoul)");
        sender.sendMessage("§7/mrts interval <틱> §f- 동기화 주기(ticks) 설정");
        sender.sendMessage("§7/mrts moon <on|off> §f- 달의 위상 동기화 ON/OFF");
        sender.sendMessage("§7/mrts sleep <on|off> §f- 침대 밤 스킵 차단 ON/OFF");
        sender.sendMessage("§7/mrts toggle §f- 실시간 동기화 ON/OFF");
        sender.sendMessage("§7/mrts reload §f- 설정 파일 수동 리로드");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filterPrefix(List.of("gui", "status", "set", "timezone", "interval", "moon", "sleep", "toggle", "reload"), args[0]);
        }
        if (args.length == 2) {
            return switch (args[0].toLowerCase()) {
                case "status", "gui" -> filterPrefix(getWorldNames(), args[1]);
                case "timezone" -> filterPrefix(LocationPreset.TIMEZONE_PRESETS, args[1]);
                case "moon", "sleep" -> filterPrefix(List.of("on", "off"), args[1]);
                case "interval" -> filterPrefix(List.of("20", "60", "100", "200"), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("set")) {
            return filterPrefix(getWorldNames(), args[3]);
        }
        return List.of();
    }

    private List<String> getWorldNames() {
        List<String> names = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            names.add(world.getName());
        }
        return names;
    }

    private List<String> filterPrefix(List<String> candidates, String input) {
        String lower = input.toLowerCase();
        List<String> matches = new ArrayList<>();
        for (String candidate : candidates) {
            if (candidate.toLowerCase().startsWith(lower)) {
                matches.add(candidate);
            }
        }
        return matches;
    }
}
