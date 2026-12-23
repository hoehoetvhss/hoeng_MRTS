package com.hoeng.mrts.bukkit.gui;

import com.hoeng.mrts.astronomy.SunCalculationResult;
import com.hoeng.mrts.bukkit.HoengMrtsBukkitPlugin;
import com.hoeng.mrts.config.LocationPreset;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.sync.TimeSyncService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class BukkitConfigGui implements Listener {
    private static final int INVENTORY_SIZE = 27;
    private static final int SLOT_STATUS = 4;
    private static final int SLOT_TOGGLE_GLOBAL = 10;
    private static final int SLOT_TOGGLE_WORLD = 11;
    private static final int SLOT_TOGGLE_MOON = 12;
    private static final int SLOT_TOGGLE_SLEEP = 13;
    private static final int SLOT_INTERVAL = 14;
    private static final int SLOT_TIMEZONE = 15;
    private static final int SLOT_RELOAD = 16;
    private static final int SLOT_PRESET_START = 19;

    private final HoengMrtsBukkitPlugin plugin;

    public BukkitConfigGui(HoengMrtsBukkitPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String worldName) {
        GuiHolder holder = new GuiHolder(worldName);
        Inventory inventory = Bukkit.createInventory(holder, INVENTORY_SIZE, "§6hoeng_MRTS 설정 §8(" + worldName + ")");
        holder.setInventory(inventory);
        render(inventory, worldName);
        player.openInventory(inventory);
    }

    private void render(Inventory inventory, String worldName) {
        inventory.clear();
        MrtsConfig config = plugin.getSyncService().getConfig();
        boolean worldEnabled = config.findWorldConfig(worldName).map(w -> w.enabled()).orElse(false);

        ItemStack filler = createItem(Material.GLASS_PANE, " ", List.of());
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            inventory.setItem(i, filler);
        }

        inventory.setItem(SLOT_STATUS, buildStatusItem(worldName, config));
        inventory.setItem(SLOT_TOGGLE_GLOBAL, createItem(
                config.enabled() ? Material.EMERALD : Material.REDSTONE,
                "§e전체 동기화: " + (config.enabled() ? "§aON" : "§cOFF"),
                List.of("§7클릭하여 실시간 동기화를 켜거나 끕니다.")
        ));
        inventory.setItem(SLOT_TOGGLE_WORLD, createItem(
                worldEnabled ? Material.GRASS_BLOCK : Material.DIRT,
                "§e월드 동기화 (" + worldName + "): " + (worldEnabled ? "§aON" : "§cOFF"),
                List.of("§7클릭하여 이 월드의 동기화를 켜거나 끕니다.")
        ));
        inventory.setItem(SLOT_TOGGLE_MOON, createItem(
                config.syncMoonPhase() ? Material.GLOWSTONE : Material.COAL_BLOCK,
                "§e달의 위상 동기화: " + (config.syncMoonPhase() ? "§aON" : "§cOFF"),
                List.of("§7실제 달 모양(8단계)을 밤하늘에 반영합니다.")
        ));
        inventory.setItem(SLOT_TOGGLE_SLEEP, createItem(
                config.preventSleepSkip() ? Material.LANTERN : Material.SOUL_LANTERN,
                "§e침대 밤 스킵 차단: " + (config.preventSleepSkip() ? "§aON" : "§cOFF"),
                List.of("§7ON 시 침대는 스폰 포인트 설정만 가능합니다.")
        ));
        inventory.setItem(SLOT_INTERVAL, createItem(
                Material.REPEATER,
                "§e동기화 주기: §f" + config.updateIntervalTicks() + " ticks",
                List.of("§7좌클릭: +10 ticks", "§7우클릭: -10 ticks (최소 1)")
        ));
        inventory.setItem(SLOT_TIMEZONE, createItem(
                Material.COMPASS,
                "§e타임존: §f" + config.timezone(),
                List.of("§7클릭하여 주요 타임존 프리셋을 순환합니다.", "§7직접 지정: /mrts timezone <IANA>")
        ));
        inventory.setItem(SLOT_RELOAD, createItem(
                Material.WRITABLE_BOOK,
                "§b구성 파일 다시 불러오기",
                List.of("§7config.yml의 변경 사항을 즉시 반영합니다.")
        ));

        for (int i = 0; i < LocationPreset.DEFAULTS.size(); i++) {
            LocationPreset preset = LocationPreset.DEFAULTS.get(i);
            inventory.setItem(SLOT_PRESET_START + i, createItem(
                    Material.FILLED_MAP,
                    "§a좌표 프리셋: §f" + preset.displayName(),
                    List.of(
                            String.format("§7위도: §f%.4f", preset.location().latitude()),
                            String.format("§7경도: §f%.4f", preset.location().longitude()),
                            "§e클릭하여 '" + worldName + "'에 즉시 적용"
                    )
            ));
        }
    }

    private ItemStack buildStatusItem(String worldName, MrtsConfig config) {
        Optional<TimeSyncService.WorldStatus> statusOpt = plugin.getSyncService().getWorldStatus(worldName);
        List<String> lore = new ArrayList<>();
        if (statusOpt.isPresent()) {
            TimeSyncService.WorldStatus status = statusOpt.get();
            SunCalculationResult calc = status.calculation();
            ZoneId zone = status.displayZone();
            lore.add(String.format("§7좌표: §f%.4f, %.4f", status.location().latitude(), status.location().longitude()));
            lore.add("§7타임존: §f" + config.timezone());
            lore.add("§7일출: §f" + TimeSyncService.formatInstant(calc.sunrise(), zone));
            lore.add("§7남중: §f" + TimeSyncService.formatInstant(calc.noon(), zone));
            lore.add("§7일몰: §f" + TimeSyncService.formatInstant(calc.sunset(), zone));
            lore.add("§7현재 틱: §f" + calc.dayTime() + " §7| 달 위상: §f" + calc.moonPhase());
        } else {
            lore.add("§c이 월드는 아직 동기화 목록에 없습니다.");
            lore.add("§7아래 월드 토글 또는 프리셋을 클릭해 등록하세요.");
        }
        return createItem(Material.CLOCK, "§6현재 태양 동기화 상태", lore);
    }

    private ItemStack createItem(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuiHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() != event.getInventory()) {
            return;
        }

        int slot = event.getRawSlot();
        String worldName = holder.worldName();
        MrtsConfig current = plugin.getSyncService().getConfig();

        if (slot == SLOT_TOGGLE_GLOBAL) {
            plugin.applyAndSaveConfig(current.withEnabled(!current.enabled()));
            render(event.getInventory(), worldName);
            return;
        }
        if (slot == SLOT_TOGGLE_WORLD) {
            boolean nextEnabled = !current.findWorldConfig(worldName).map(w -> w.enabled()).orElse(false);
            plugin.applyAndSaveConfig(current.withWorldEnabled(worldName, nextEnabled));
            render(event.getInventory(), worldName);
            return;
        }
        if (slot == SLOT_TOGGLE_MOON) {
            plugin.applyAndSaveConfig(current.withSyncMoonPhase(!current.syncMoonPhase()));
            render(event.getInventory(), worldName);
            return;
        }
        if (slot == SLOT_TOGGLE_SLEEP) {
            plugin.applyAndSaveConfig(current.withPreventSleepSkip(!current.preventSleepSkip()));
            render(event.getInventory(), worldName);
            return;
        }
        if (slot == SLOT_INTERVAL) {
            int delta = event.isRightClick() ? -10 : 10;
            int nextInterval = Math.max(1, current.updateIntervalTicks() + delta);
            plugin.applyAndSaveConfig(current.withUpdateIntervalTicks(nextInterval));
            render(event.getInventory(), worldName);
            return;
        }
        if (slot == SLOT_TIMEZONE) {
            List<String> presets = LocationPreset.TIMEZONE_PRESETS;
            int idx = presets.indexOf(current.timezone());
            String nextTimezone = presets.get((idx + 1) % presets.size());
            plugin.applyAndSaveConfig(current.withTimezone(nextTimezone));
            render(event.getInventory(), worldName);
            return;
        }
        if (slot == SLOT_RELOAD) {
            plugin.reloadPluginConfig();
            render(event.getInventory(), worldName);
            player.sendMessage("§a[hoeng_MRTS] §f설정을 다시 불러왔습니다.");
            return;
        }
        int presetIndex = slot - SLOT_PRESET_START;
        if (presetIndex >= 0 && presetIndex < LocationPreset.DEFAULTS.size()) {
            LocationPreset preset = LocationPreset.DEFAULTS.get(presetIndex);
            plugin.applyAndSaveConfig(current.withWorldLocation(worldName, preset.location()));
            render(event.getInventory(), worldName);
            player.sendMessage("§a[hoeng_MRTS] §f'" + worldName + "' 좌표가 " + preset.displayName() + " 기준으로 설정되었습니다.");
        }
    }

    private static final class GuiHolder implements InventoryHolder {
        private final String worldName;
        private Inventory inventory;

        private GuiHolder(String worldName) {
            this.worldName = worldName;
        }

        private String worldName() {
            return worldName;
        }

        private void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
