package fun.ascent.skyblock.dungeon_hub.gui;

import fun.ascent.common.StringUtility;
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
import java.util.List;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

/**
 * Mort's Catacombs floor selection menu (Normal + Master Mode).
 */
public final class DungeonFloorMenu {

    private static final int CLOSE_SLOT = 49;
    private static final Map<String, String> FLOOR_INFO = Map.ofEntries(
            Map.entry("E", "<gray>Boss: <red>The Watcher"),
            Map.entry("F1", "<gray>Boss: <red>Bonzo"),
            Map.entry("M1", "<gray>Boss: <red>Master Bonzo"),
            Map.entry("F2", "<gray>Boss: <red>Scarf"),
            Map.entry("M2", "<gray>Boss: <red>Master Scarf"),
            Map.entry("F3", "<gray>Boss: <red>The Professor"),
            Map.entry("M3", "<gray>Boss: <red>Master Professor"),
            Map.entry("F4", "<gray>Boss: <red>Thorn"),
            Map.entry("M4", "<gray>Boss: <red>Master Thorn"),
            Map.entry("F5", "<gray>Boss: <red>Livid"),
            Map.entry("M5", "<gray>Boss: <red>Master Livid"),
            Map.entry("F6", "<gray>Boss: <red>Sadan"),
            Map.entry("M6", "<gray>Boss: <red>Master Sadan"),
            Map.entry("F7", "<gray>Boss: <red>Necron"),
            Map.entry("M7", "<gray>Boss: <red>Master Necron")
    );

    private DungeonFloorMenu() {}

    public static void open(Player rawPlayer) {
        if (!(rawPlayer instanceof SkyblockPlayer player)) return;

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW,
                Component.text("The Catacombs - Floor Selection"));

        ItemStack filler = ItemStack.builder(Material.BLACK_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);

        Map<Integer, String> slotToFloor = new HashMap<>();

        inv.setItemStack(4, ItemStackCreator.getStack(
                "<red><bold>The Catacombs",
                Material.NETHER_STAR,
                1,
                "<gray>Select a floor to enter.",
                "",
                "<gray>Normal floors: <white>Entrance, F1 - F7",
                "<gray>Master Mode: <light_purple>M1 - M7",
                "",
                "<yellow>Click a floor to enter!"
        ).build());
        inv.setItemStack(22, ItemStackCreator.getStack(
                "<green>Normal Floors",
                Material.ZOMBIE_HEAD,
                1,
                "<gray>Entrance and Floors I - VII"
        ).build());
        inv.setItemStack(31, ItemStackCreator.getStack(
                "<light_purple>Master Mode",
                Material.WITHER_SKELETON_SKULL,
                1,
                "<gray>Harder floors with stronger mobs",
                "<gray>and better rewards."
        ).build());

        // Normal floors: E + F1..F7 in row 2 (slots 10..17? use 9..17 with E at 10)
        addFloor(inv, slotToFloor, 10, "E");
        for (int i = 1; i <= 7; i++) {
            addFloor(inv, slotToFloor, 10 + i, "F" + i);
        }
        // Master floors: M1..M7 in row 4 slots 28..34? use 29..35
        for (int i = 1; i <= 7; i++) {
            addFloor(inv, slotToFloor, 28 + i, "M" + i);
        }

        inv.setItemStack(CLOSE_SLOT, ItemStackCreator.getStack(
                "<red>Close", Material.BARRIER, 1, "<gray>Close this menu"
        ).build());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();
            if (slot == CLOSE_SLOT) {
                player.closeInventory();
                return;
            }
            String floor = slotToFloor.get(slot);
            if (floor == null) return;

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
        });

        player.openInventory(inv);
    }

    private static void addFloor(Inventory inv, Map<Integer, String> slotToFloor, int slot, String floor) {
        boolean master = floor.startsWith("M");
        boolean entrance = floor.equals("E");
        Material material = entrance ? Material.IRON_DOOR
                : master ? Material.WITHER_SKELETON_SKULL
                : Material.ZOMBIE_HEAD;
        String name = (master ? "<light_purple>" : "<red>") + DungeonFloors.displayName(floor);
        String boss = FLOOR_INFO.getOrDefault(floor, "<gray>Boss: <red>Unknown");
        List<String> lore = List.of(
                boss,
                "<gray>Mobs: <white>" + floorMobCount(floor),
                "<gray>Completion XP: <aqua>" + floorXp(floor),
                "",
                "<yellow>Click to enter!"
        );
        inv.setItemStack(slot, ItemStackCreator.getStack(name, material, 1, lore).build());
        slotToFloor.put(slot, floor);
    }

    private static String floorMobCount(String floor) {
        int n = DungeonFloors.floorNumber(floor);
        if (floor.equals("E")) return "~17";
        return switch (n) {
            case 1 -> "~17";
            case 2 -> "~26";
            case 3, 4 -> "~33";
            case 5, 6, 7 -> "~42";
            default -> "~17";
        };
    }

    private static String floorXp(String floor) {
        int n = DungeonFloors.floorNumber(floor);
        double[] xp = {100, 250, 600, 1400, 3000, 6500, 14000, 30000};
        double value = xp[Math.max(0, Math.min(7, n))] * (DungeonFloors.isMaster(floor) ? 2.0 : 1.0);
        return String.valueOf((int) value);
    }
}
