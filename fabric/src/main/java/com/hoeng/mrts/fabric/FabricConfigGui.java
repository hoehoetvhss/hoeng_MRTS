package com.hoeng.mrts.fabric;

import com.hoeng.mrts.astronomy.SunCalculationResult;
import com.hoeng.mrts.config.LocationPreset;
import com.hoeng.mrts.config.MrtsConfig;
import com.hoeng.mrts.sync.TimeSyncService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class FabricConfigGui {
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

    private FabricConfigGui() {
    }

    public static void open(ServerPlayer player, HoengMrtsFabricMod mod, String worldName) {
        player.openMenu(new SimpleMenuProvider(
                (syncId, playerInventory, p) -> new ConfigChestMenu(syncId, playerInventory, mod, worldName),
                Component.literal("§6hoeng_MRTS 설정 §8(" + worldName + ")")
        ));
    }

    private static final class ConfigChestMenu extends ChestMenu {
        private final SimpleContainer container;
        private final HoengMrtsFabricMod mod;
        private final String worldName;

        private ConfigChestMenu(int syncId, Inventory playerInventory, HoengMrtsFabricMod mod, String worldName) {
            this(syncId, playerInventory, new SimpleContainer(INVENTORY_SIZE), mod, worldName);
        }

        private ConfigChestMenu(
                int syncId,
                Inventory playerInventory,
                SimpleContainer container,
                HoengMrtsFabricMod mod,
                String worldName
        ) {
            super(MenuType.GENERIC_9x3, syncId, playerInventory, container, 3);
            this.container = container;
            this.mod = mod;
            this.worldName = worldName;
            render();
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public void clicked(int slotIndex, int buttonNum, ContainerInput containerInput, Player player) {
            if (slotIndex < 0 || slotIndex >= INVENTORY_SIZE) {
                return;
            }
            TimeSyncService syncService = mod.getSyncService();
            if (syncService == null) {
                return;
            }

            MrtsConfig current = syncService.getConfig();
            if (slotIndex == SLOT_TOGGLE_GLOBAL) {
                mod.applyAndSaveConfig(current.withEnabled(!current.enabled()));
                render();
                return;
            }
            if (slotIndex == SLOT_TOGGLE_WORLD) {
                boolean nextEnabled = !current.findWorldConfig(worldName).map(w -> w.enabled()).orElse(false);
                mod.applyAndSaveConfig(current.withWorldEnabled(worldName, nextEnabled));
                render();
                return;
            }
            if (slotIndex == SLOT_TOGGLE_MOON) {
                mod.applyAndSaveConfig(current.withSyncMoonPhase(!current.syncMoonPhase()));
                render();
                return;
            }
            if (slotIndex == SLOT_TOGGLE_SLEEP) {
                mod.applyAndSaveConfig(current.withPreventSleepSkip(!current.preventSleepSkip()));
                render();
                return;
            }
            if (slotIndex == SLOT_INTERVAL) {
                int delta = buttonNum == 1 ? -10 : 10;
                int nextInterval = Math.max(1, current.updateIntervalTicks() + delta);
                mod.applyAndSaveConfig(current.withUpdateIntervalTicks(nextInterval));
                render();
                return;
            }
            if (slotIndex == SLOT_TIMEZONE) {
                List<String> presets = LocationPreset.TIMEZONE_PRESETS;
                int idx = presets.indexOf(current.timezone());
                String nextTimezone = presets.get((idx + 1) % presets.size());
                mod.applyAndSaveConfig(current.withTimezone(nextTimezone));
                render();
                return;
            }
            if (slotIndex == SLOT_RELOAD) {
                mod.reloadConfig();
                render();
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.sendSystemMessage(Component.literal("§a[hoeng_MRTS] §f설정을 다시 불러왔습니다."));
                }
                return;
            }

            int presetIndex = slotIndex - SLOT_PRESET_START;
            if (presetIndex >= 0 && presetIndex < LocationPreset.DEFAULTS.size()) {
                LocationPreset preset = LocationPreset.DEFAULTS.get(presetIndex);
                mod.applyAndSaveConfig(current.withWorldLocation(worldName, preset.location()));
                render();
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.sendSystemMessage(Component.literal(
                            "§a[hoeng_MRTS] §f'" + worldName + "' 좌표가 " + preset.displayName() + " 기준으로 설정되었습니다."
                    ));
                }
            }
        }

        private void render() {
            TimeSyncService syncService = mod.getSyncService();
            if (syncService == null) {
                return;
            }
            MrtsConfig config = syncService.getConfig();
            boolean worldEnabled = config.findWorldConfig(worldName).map(w -> w.enabled()).orElse(false);

            ItemStack filler = createItem(Items.GLASS_PANE, " ", List.of());
            for (int i = 0; i < INVENTORY_SIZE; i++) {
                container.setItem(i, filler.copy());
            }

            container.setItem(SLOT_STATUS, buildStatusItem(syncService, config));
            container.setItem(SLOT_TOGGLE_GLOBAL, createItem(
                    config.enabled() ? Items.EMERALD : Items.REDSTONE,
                    "§e전체 동기화: " + (config.enabled() ? "§aON" : "§cOFF"),
                    List.of("§7클릭하여 실시간 동기화를 켜거나 끕니다.")
            ));
            container.setItem(SLOT_TOGGLE_WORLD, createItem(
                    worldEnabled ? Items.GRASS_BLOCK : Items.DIRT,
                    "§e월드 동기화 (" + worldName + "): " + (worldEnabled ? "§aON" : "§cOFF"),
                    List.of("§7클릭하여 이 월드의 동기화를 켜거나 끕니다.")
            ));
            container.setItem(SLOT_TOGGLE_MOON, createItem(
                    config.syncMoonPhase() ? Items.GLOWSTONE : Items.COAL_BLOCK,
                    "§e달의 위상 동기화: " + (config.syncMoonPhase() ? "§aON" : "§cOFF"),
                    List.of("§7실제 달 모양(8단계)을 밤하늘에 반영합니다.")
            ));
            container.setItem(SLOT_TOGGLE_SLEEP, createItem(
                    config.preventSleepSkip() ? Items.LANTERN : Items.SOUL_LANTERN,
                    "§e침대 밤 스킵 차단: " + (config.preventSleepSkip() ? "§aON" : "§cOFF"),
                    List.of("§7ON 시 침대는 스폰 포인트 설정만 가능합니다.")
            ));
            container.setItem(SLOT_INTERVAL, createItem(
                    Items.REPEATER,
                    "§e동기화 주기: §f" + config.updateIntervalTicks() + " ticks",
                    List.of("§7좌클릭: +10 ticks", "§7우클릭: -10 ticks (최소 1)")
            ));
            container.setItem(SLOT_TIMEZONE, createItem(
                    Items.COMPASS,
                    "§e타임존: §f" + config.timezone(),
                    List.of("§7클릭하여 주요 타임존 프리셋을 순환합니다.", "§7직접 지정: /mrts timezone <IANA>")
            ));
            container.setItem(SLOT_RELOAD, createItem(
                    Items.WRITABLE_BOOK,
                    "§b구성 파일 다시 불러오기",
                    List.of("§7hoeng_mrts.json의 변경 사항을 즉시 반영합니다.")
            ));

            for (int i = 0; i < LocationPreset.DEFAULTS.size(); i++) {
                LocationPreset preset = LocationPreset.DEFAULTS.get(i);
                container.setItem(SLOT_PRESET_START + i, createItem(
                        Items.FILLED_MAP,
                        "§a좌표 프리셋: §f" + preset.displayName(),
                        List.of(
                                String.format("§7위도: §f%.4f", preset.location().latitude()),
                                String.format("§7경도: §f%.4f", preset.location().longitude()),
                                "§e클릭하여 '" + worldName + "'에 즉시 적용"
                        )
                ));
            }
            broadcastChanges();
        }

        private ItemStack buildStatusItem(TimeSyncService syncService, MrtsConfig config) {
            Optional<TimeSyncService.WorldStatus> statusOpt = syncService.getWorldStatus(worldName);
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
            return createItem(Items.CLOCK, "§6현재 태양 동기화 상태", lore);
        }

        private static ItemStack createItem(Item item, String name, List<String> loreLines) {
            ItemStack stack = new ItemStack(item);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
            if (!loreLines.isEmpty()) {
                List<Component> components = new ArrayList<>(loreLines.size());
                for (String line : loreLines) {
                    components.add(Component.literal(line));
                }
                stack.set(DataComponents.LORE, new ItemLore(components));
            }
            return stack;
        }
    }
}
