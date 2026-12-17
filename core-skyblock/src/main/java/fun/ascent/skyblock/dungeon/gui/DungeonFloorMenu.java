package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.common.redis.RedisManager;
import fun.ascent.common.util.ProxyTransfer;
import fun.ascent.skyblock.dungeon.DungeonFloors;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.ProfileManager;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static fun.ascent.common.StringUtility.text;

/**
 * Mort's "Catacombs Gate" menu, matching the current Hypixel floor selector
 * (normal floors and Master Mode page).
 */
public final class DungeonFloorMenu {

    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    private static final String[] FLOOR_DESCRIPTIONS = {
            "<dark_gray>Stalker</dark_gray>",
            "<dark_gray>New Necromancer</dark_gray>",
            "<dark_gray>Apprentice Necromancer</dark_gray>",
            "<dark_gray>Professor</dark_gray>",
            "<dark_gray>Shaman Necromancer</dark_gray>",
            "<dark_gray>Master Necromancer</dark_gray>",
            "<dark_gray>Necromancer Lord</dark_gray>",
            "<dark_gray>The Wither Lords</dark_gray>"
    };

    private static final Set<UUID> AUTO_READY = new HashSet<>();
    private static final Map<UUID, String> SELECTED_CLASS = new HashMap<>();

    private DungeonFloorMenu() {}

    public static void open(Player rawPlayer) {
        open(rawPlayer, false);
    }

    public static void open(Player rawPlayer, boolean masterMode) {
        if (!(rawPlayer instanceof SkyblockPlayer player)) return;

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Catacombs Gate"));
        ItemStack filler = ItemStack.builder(Material.BLACK_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);

        Map<Integer, String> slotToFloor = new HashMap<>();

        if (!masterMode) {
            addFloor(inv, slotToFloor, 11, "E", false);
            addFloor(inv, slotToFloor, 12, "F1", false);
            addFloor(inv, slotToFloor, 13, "F2", false);
            addFloor(inv, slotToFloor, 14, "F3", false);
            addFloor(inv, slotToFloor, 15, "F4", false);
            addFloor(inv, slotToFloor, 21, "F5", false);
            addFloor(inv, slotToFloor, 22, "F6", false);
            addFloor(inv, slotToFloor, 23, "F7", false);
        } else {
            addFloor(inv, slotToFloor, 12, "M1", true);
            addFloor(inv, slotToFloor, 13, "M2", true);
            addFloor(inv, slotToFloor, 14, "M3", true);
            addFloor(inv, slotToFloor, 15, "M4", true);
            addFloor(inv, slotToFloor, 21, "M5", true);
            addFloor(inv, slotToFloor, 22, "M6", true);
            addFloor(inv, slotToFloor, 23, "M7", true);
        }

        inv.setItemStack(40, ItemStackCreator.getStack(
                masterMode ? "<green>Master Mode" : "<red>Master Mode",
                masterMode ? Material.REDSTONE_BLOCK : Material.REDSTONE,
                1,
                "<gray><italic>Like normal Dungeons... but</italic>",
                "<gray><italic>more hardcore.</italic>",
                "",
                "<yellow>Click to toggle!"
        ).build());

        inv.setItemStack(45, ItemStackCreator.getStack(
                "<green>Dungeon Classes", Material.NETHER_STAR, 1,
                "<gray>View and select a dungeon class.",
                "",
                "<green>Currently Selected: <aqua>" + selectedClass(player) + "</aqua>",
                "",
                "<yellow>Click to open!"
        ).build());
        inv.setItemStack(48, ItemStackCreator.getStack(
                "<green>Find a Party", Material.REDSTONE_BLOCK, 1,
                "<gray>Use the Party Finder to join a",
                "<gray>party queued for the dungeon.",
                "",
                "<yellow>Click to browse!"
        ).build());
        inv.setItemStack(49, ItemStackCreator.getStack("<red>Close", Material.BARRIER, 1).build());
        boolean auto = AUTO_READY.contains(player.getUuid());
        inv.setItemStack(50, ItemStackCreator.getStack(
                "<green>Toggle Auto Ready Up",
                auto ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE,
                1,
                "<gray>Auto ready up when joining <green>The Catacombs",
                "<gray>if you have the requirements, so you don't",
                "<gray>have to!",
                "",
                auto ? "<green>Currently: Enabled" : "<red>Currently: Disabled",
                "<yellow>Click to toggle!"
        ).build());
        inv.setItemStack(52, ItemStackCreator.getStack(
                "<green>Catacombs Profile", Material.OAK_SIGN, 1,
                "<gray>View your statistics, best",
                "<gray>performances, and more for <red>The",
                "<red>Catacombs<gray>!",
                "",
                "<yellow>Click to view!"
        ).build());
        inv.setItemStack(53, ItemStackCreator.getStack(
                "<green>Dungeon Rules and Tips", Material.REDSTONE_TORCH, 1,
                "<gray>SkyBlock Dungeons has special",
                "<gray>rules! Some things inside",
                "<gray>Dungeons work differently than",
                "<gray>they do in regular SkyBlock.",
                "<gray>This menu describes the list of",
                "<gray>changes!",
                "",
                "<yellow>Click to view!"
        ).build());

        final boolean currentMaster = masterMode;
        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();

            if (slot == 40) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1.2f));
                open(player, !currentMaster);
                return;
            }
            if (slot == 49) {
                player.closeInventory();
                return;
            }
            if (slot == 45) {
                openClassesMenu(player, currentMaster);
                return;
            }
            if (slot == 48) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                player.sendMessage(text("<green>Party Finder <gray>- no public parties are queued right now."));
                player.sendMessage(text("<gray>Queue for a floor directly or invite friends to your party."));
                return;
            }
            if (slot == 50) {
                boolean now = !AUTO_READY.contains(player.getUuid());
                if (now) AUTO_READY.add(player.getUuid()); else AUTO_READY.remove(player.getUuid());
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                open(player, currentMaster);
                return;
            }
            if (slot == 52) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                player.sendMessage(text("<green><bold>Catacombs Profile"));
                player.sendMessage(text("<gray>Class: <aqua>" + selectedClass(player)));
                player.sendMessage(text("<gray>Auto Ready Up: " + (AUTO_READY.contains(player.getUuid()) ? "<green>Enabled" : "<red>Disabled")));
                player.sendMessage(text("<gray>Use <yellow>/dungeon <floor> <gray>or Mort's floor selector to enter a floor."));
                return;
            }
            if (slot == 53) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                player.sendMessage(text("<green><bold>Dungeon Rules and Tips"));
                player.sendMessage(text("<gray>- Clear rooms to earn <yellow>Wither Keys <gray>and open <red>Wither Doors<gray>."));
                player.sendMessage(text("<gray>- Clear the room before the Blood Room to earn a <red>Blood Key<gray>."));
                player.sendMessage(text("<gray>- Right-click a coal <red>Wither Door <gray>with a key to open it."));
                player.sendMessage(text("<gray>- Defeat The Watcher's undead and the floor boss to clear the dungeon."));
                return;
            }

            String floor = slotToFloor.get(slot);
            if (floor == null) return;
            queueFloor(player, floor);
        });

        player.openInventory(inv);
    }

    private static String selectedClass(SkyblockPlayer player) {
        return SELECTED_CLASS.getOrDefault(player.getUuid(), "Berserk");
    }

    private static void openClassesMenu(SkyblockPlayer player, boolean masterMode) {
        Inventory inv = new Inventory(InventoryType.CHEST_3_ROW, Component.text("Dungeon Classes"));
        ItemStack filler = ItemStack.builder(Material.BLACK_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);

        String[][] classes = {
                {"Healer", "<green>[Lvl 0] Healer", "Renew", "Healing Aura", "Revive", "Orbies", "Soul Tether", "Overheal"},
                {"Mage", "<gray>[Lvl 0] <green>Mage", "Mage Staff", "Efficient Spells", "Guided Sheep", "Thunderstorm"},
                {"Berserk", "<gray>[Lvl 0] <green>Berserk", "Bloodlust", "Lust for Blood", "Indomitable", "Weapon Master"},
                {"Archer", "<gray>[Lvl 0] <green>Archer", "Doubleshot", "Bone Plating", "Bouncy Arrows"},
                {"Tank", "<gray>[Lvl 0] <green>Tank", "Protective Barrier", "Taunt", "Absorption"}
        };
        Material[] mats = {Material.SPLASH_POTION, Material.BLAZE_ROD, Material.IRON_SWORD, Material.BOW, Material.SHIELD};
        int[] slots = {10, 11, 12, 13, 14};
        for (int i = 0; i < classes.length; i++) {
            String id = classes[i][0];
            java.util.List<String> lore = new java.util.ArrayList<>();
            for (int j = 2; j < classes[i].length; j++) lore.add("<dark_gray>• <green>" + classes[i][j]);
            lore.add("");
            lore.add("<green>Click to select!");
            inv.setItemStack(slots[i], ItemStackCreator.getStack(classes[i][1], mats[i], 1, lore).build());
        }
        inv.setItemStack(22, ItemStackCreator.getStack("<red>Close", Material.BARRIER, 1).build());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();
            if (slot == 22) { player.closeInventory(); return; }
            for (int i = 0; i < slots.length; i++) {
                if (slots[i] == slot) {
                    SELECTED_CLASS.put(player.getUuid(), classes[i][0]);
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1.2f));
                    player.sendMessage(text("<green>Selected dungeon class: <aqua>" + classes[i][0]));
                    open(player, masterMode);
                    return;
                }
            }
        });
        player.openInventory(inv);
    }

    private static void addFloor(Inventory inv, Map<Integer, String> slotToFloor, int slot, String floor, boolean master) {
        boolean entrance = floor.equals("E");
        int n = DungeonFloors.floorNumber(floor);
        String roman = (n >= 1 && n <= 7) ? ROMAN[n - 1] : "";
        String title;
        if (master) {
            title = "<green><bold>MASTER MODE</bold></green><green> Catacombs <dark_gray>- <yellow>Floor " + roman;
        } else if (entrance) {
            title = "<green>The Catacombs <dark_gray>- <yellow>Entrance";
        } else {
            title = "<green>The Catacombs <dark_gray>- <yellow>Floor " + roman;
        }
        Material material = entrance ? Material.IRON_DOOR
                : master ? Material.WITHER_SKELETON_SKULL
                : Material.ZOMBIE_HEAD;
        String size = switch (n) {
            case 0, 1 -> "<aqua>Tiny";
            case 2, 3, 4 -> "<aqua>Small";
            case 5, 6 -> "<aqua>Medium";
            default -> "<aqua>Large";
        };
        String boss = DungeonFloors.bossName(floor);
        String desc = FLOOR_DESCRIPTIONS[Math.max(0, Math.min(7, n))];
        java.util.List<String> lore = new java.util.ArrayList<>();
        lore.add("<gray>Dungeon Size: " + size);
        lore.add("<gray>Party size: <green>2-5");
        lore.add("");
        lore.add("<gray>Boss: <red>" + (master ? "<bold>MASTER</bold> " : "") + boss);
        lore.add(desc);
        lore.add("");
        lore.add("<yellow>Click to queue for dungeon!");
        inv.setItemStack(slot, ItemStackCreator.getStack(title, material, 1, lore).build());
        slotToFloor.put(slot, floor);
    }

    private static void queueFloor(SkyblockPlayer player, String floor) {
        String server = DungeonFloors.findDungeonServer();
        if (server == null) {
            player.sendMessage(text("<red>Dungeon server is currently offline!"));
            player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 1f, 1f));
            return;
        }
        try {
            RedisManager.get().setPendingDungeonFloor(player.getUuid().toString(), floor);
        } catch (Exception e) {
            player.sendMessage(text("<red>Dungeon queue is unavailable right now."));
            return;
        }
        if (player.getActiveProfile() != null) {
            try {
                ProfileManager.saveProfile(player.getActiveProfile().profileID);
            } catch (Exception ignored) {}
        }
        player.closeInventory();
        player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1.2f));
        player.sendMessage(text("<green>Entering <red>" + DungeonFloors.displayName(floor) + "<green>..."));
        ProxyTransfer.send(player, server);
    }
}
