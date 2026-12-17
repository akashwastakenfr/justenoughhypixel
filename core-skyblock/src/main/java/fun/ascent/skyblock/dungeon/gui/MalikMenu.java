package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import static fun.ascent.common.StringUtility.text;

/**
 * Malik's "Dungeon Blacksmith" menu, matching the current Hypixel layout.
 */
public final class MalikMenu {

    public static final int SALVAGE_SLOT = 20;
    public static final int ESSENCE_CRAFTING_SLOT = 22;
    public static final int ESSENCE_SHOP_SLOT = 24;
    public static final int CLOSE_SLOT = 49;

    private MalikMenu() {}

    public static void open(Player rawPlayer) {
        if (!(rawPlayer instanceof SkyblockPlayer player)) return;

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Dungeon Blacksmith"));
        ItemStack filler = ItemStack.builder(Material.BLACK_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);

        inv.setItemStack(SALVAGE_SLOT, ItemStackCreator.getStack(
                "<green>Salvage Items", Material.BEACON, 1,
                "<gray>Salvage weapons and armor for",
                "<gray>materials.",
                "",
                "<yellow>Click to view!"
        ).build());

        inv.setItemStack(ESSENCE_CRAFTING_SLOT, ItemStackCreator.getStack(
                "<green>Essence Crafting", Material.ZOMBIE_HEAD, 1,
                "<gray>Upgrade items or convert regular",
                "<gray>items into Dungeon items using",
                "<dark_purple>Essence<gray>!",
                "",
                "<yellow>Click to view!"
        ).build());

        inv.setItemStack(ESSENCE_SHOP_SLOT, ItemStackCreator.getStack(
                "<green>Essence Shop", Material.NETHER_STAR, 1,
                "<gray>Exchange <dark_purple>Undead Essence <gray>and",
                "<gray>Wither Essence <gray>for items and",
                "<gray>perks!",
                "",
                "<yellow>Click to view!"
        ).build());

        inv.setItemStack(CLOSE_SLOT, ItemStackCreator.getStack("<red>Close", Material.BARRIER, 1).build());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();
            switch (slot) {
                case SALVAGE_SLOT -> {
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                    openSalvageMenu(player);
                }
                case ESSENCE_CRAFTING_SLOT -> {
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                    player.sendMessage(text("<green>Essence Crafting <gray>- select a dungeon item in your inventory to upgrade it with Essence."));
                    player.sendMessage(text("<gray>Essence crafting is being wired up; use <yellow>/anvil <gray>for reforging and combining in the meantime."));
                }
                case ESSENCE_SHOP_SLOT -> {
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                    player.sendMessage(text("<green>Essence Shop <gray>- exchange Undead Essence and Wither Essence for items and perks."));
                }
                case CLOSE_SLOT -> player.closeInventory();
                default -> {}
            }
        });

        player.openInventory(inv);
    }

    /** Wiki-matching "Salvage Items" submenu. */
    private static void openSalvageMenu(SkyblockPlayer player) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Salvage Items"));
        ItemStack filler = ItemStack.builder(Material.BLACK_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);

        inv.setItemStack(10, ItemStackCreator.getStack(
                "<green>Empty slot", Material.GRAY_STAINED_GLASS_PANE, 1).build());
        inv.setItemStack(11, ItemStackCreator.getStack(
                "<green>Empty slot", Material.GRAY_STAINED_GLASS_PANE, 1).build());
        inv.setItemStack(12, ItemStackCreator.getStack(
                "<green>Empty slot", Material.GRAY_STAINED_GLASS_PANE, 1).build());
        inv.setItemStack(13, ItemStackCreator.getStack(
                "<green>Empty slot", Material.GRAY_STAINED_GLASS_PANE, 1).build());
        inv.setItemStack(14, ItemStackCreator.getStack(
                "<green>Empty slot", Material.GRAY_STAINED_GLASS_PANE, 1).build());
        inv.setItemStack(15, ItemStackCreator.getStack(
                "<green>Empty slot", Material.GRAY_STAINED_GLASS_PANE, 1).build());
        inv.setItemStack(16, ItemStackCreator.getStack(
                "<green>Empty slot", Material.GRAY_STAINED_GLASS_PANE, 1).build());

        inv.setItemStack(31, ItemStackCreator.getStack(
                "<red>Salvage Items", Material.BEACON, 1,
                "<gray>Select items to salvage for materials!",
                "",
                "<red>CAREFUL: Salvaging an item will delete",
                "<red>it forever!",
                "",
                "<yellow>Click items in your inventory to salvage them!"
        ).build());
        inv.setItemStack(38, ItemStackCreator.getStack(
                "<green>Essence Guide", Material.REDSTONE_TORCH, 1,
                "<gray>Use <dark_purple>Essence <gray>to upgrade items or",
                "<gray>convert them into <aqua>Dungeon items<gray>.",
                "",
                "<yellow>Click to view!"
        ).build());
        inv.setItemStack(39, ItemStackCreator.getStack(
                "<green>Go Back", Material.ARROW, 1,
                "<gray>To Dungeon Blacksmith"
        ).build());
        inv.setItemStack(40, ItemStackCreator.getStack("<red>Close", Material.BARRIER, 1).build());
        inv.setItemStack(41, ItemStackCreator.getStack(
                "<green>Add Uncommon Items", Material.LIME_WOOL, 1,
                "<gray>Insert all salvageable <green>Uncommon <gray>items",
                "<gray>dropped from mobs in your inventory."
        ).build());
        inv.setItemStack(42, ItemStackCreator.getStack(
                "<green>Add Rare Items", Material.BLUE_WOOL, 1,
                "<gray>Insert all salvageable <blue>Rare <gray>items",
                "<gray>dropped from mobs in your inventory."
        ).build());
        inv.setItemStack(43, ItemStackCreator.getStack(
                "<green>Add Epic Items", Material.PURPLE_WOOL, 1,
                "<gray>Insert all salvageable <dark_purple>Epic <gray>items",
                "<gray>dropped from mobs in your inventory."
        ).build());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();
            if (slot == 39) {
                open(player);
            } else if (slot == 40) {
                player.closeInventory();
            } else {
                player.playSound(Sound.sound(Key.key("block.beacon.deactivate"), Sound.Source.PLAYER, 0.5f, 1.4f));
                player.sendMessage(text("<gray>No salvageable dungeon items selected."));
            }
        });

        player.openInventory(inv);
    }
}
