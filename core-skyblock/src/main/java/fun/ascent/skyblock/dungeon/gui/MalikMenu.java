package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.Material;

import java.util.List;

import static fun.ascent.common.StringUtility.text;

/**
 * Malik's "Dungeon Blacksmith" menu, matching the current Hypixel layout
 * (Salvage Items at 20, Essence Crafting at 22, Essence Shop at 24, Close at 49)
 * together with the wiki-matching Salvage / Essence Crafting / Essence Shop submenus.
 */
public final class MalikMenu {

    public static final int SALVAGE_SLOT = 20;
    public static final int ESSENCE_CRAFTING_SLOT = 22;
    public static final int ESSENCE_SHOP_SLOT = 24;
    public static final int CLOSE_SLOT = 49;

    private static final List<String> ESSENCE_GUIDE_LORE = List.of(
            "§7You can use §dEssence §7to upgrade",
            "§7items or convert them into §bDungeon",
            "§bitems§7.",
            "",
            "§7Each item level upgrade §6✪ §7grants a",
            "§7§a+2% §7stat bonus and a §a+10% §7bonus",
            "§7while in Dungeons.",
            "",
            "§7Dungeon items grant stat boosts",
            "§7while you are in Dungeons based on",
            "§7your §aDungeoneering Skill §7level.",
            "",
            "§7This guide shows the different",
            "§7Essences you can obtain and which",
            "§7items can be upgraded using each",
            "§7one.",
            "",
            "§eClick to view!"
    );

    private MalikMenu() {}

    private static void playClick(SkyblockPlayer player) {
        player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
    }

    public static void open(Player rawPlayer) {
        if (!(rawPlayer instanceof SkyblockPlayer player)) return;

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Dungeon Blacksmith"));
        DungeonMenuItems.fill(inv);

        inv.setItemStack(SALVAGE_SLOT, DungeonMenuItems.stack(
                "§aSalvage Items", Material.BEACON,
                "§7Salvage weapons and armor for",
                "§7materials.",
                "",
                "§eClick to view!"
        ));

        inv.setItemStack(ESSENCE_CRAFTING_SLOT, DungeonMenuItems.stack(
                "§aEssence Crafting", DungeonMenuItems.ICON_ZOMBIE_HEART,
                "§7Upgrade items or convert regular",
                "§7items into Dungeon items using",
                "§dEssence§7!",
                "",
                "§eClick to view!"
        ));

        inv.setItemStack(ESSENCE_SHOP_SLOT, DungeonMenuItems.stack(
                "§aEssence Shop", DungeonMenuItems.ICON_WITHER_ESSENCE,
                "§7Exchange §dUndead Essence §7and",
                "§dWither Essence §7for items and",
                "§7perks!",
                "",
                "§eClick to view!"
        ));

        inv.setItemStack(CLOSE_SLOT, DungeonMenuItems.closeButton());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            switch (event.getSlot()) {
                case SALVAGE_SLOT -> {
                    playClick(player);
                    openSalvageMenu(player);
                }
                case ESSENCE_CRAFTING_SLOT -> {
                    playClick(player);
                    openEssenceCraftingMenu(player);
                }
                case ESSENCE_SHOP_SLOT -> {
                    playClick(player);
                    openEssenceShopMenu(player);
                }
                case CLOSE_SLOT -> player.closeInventory();
                default -> {}
            }
        });

        player.openInventory(inv);
    }

    private static void sendEssenceGuide(SkyblockPlayer player) {
        player.sendMessage(text("<green><bold>Essence Guide"));
        player.sendMessage(text("<gray>Use <dark_purple>Essence <gray>to upgrade items or convert them into <aqua>Dungeon items<gray>."));
        player.sendMessage(text("<gray>Each item level upgrade <gold>✪ <gray>grants a <green>+2% <gray>stat bonus and a <green>+10% <gray>bonus while in Dungeons."));
        player.sendMessage(text("<gray>Dungeon items grant stat boosts while in Dungeons based on your <green>Dungeoneering Skill <gray>level."));
    }

    /** Wiki-matching "Salvage Items" submenu. */
    private static void openSalvageMenu(SkyblockPlayer player) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Salvage Items"));
        DungeonMenuItems.fill(inv);

        // 3x7 salvage input grid (wiki: slots 11-17, 20-26, 29-35).
        for (int row = 0; row < 3; row++) {
            for (int col = 1; col <= 7; col++) {
                inv.setItemStack((row + 1) * 9 + col, DungeonMenuItems.stack(
                        "§aEmpty slot", Material.GRAY_STAINED_GLASS_PANE));
            }
        }

        inv.setItemStack(40, DungeonMenuItems.stack(
                "§cSalvage Items", Material.BEACON,
                "§7Select items to salvage for materials!",
                "",
                "§cCAREFUL: Salvaging an item will delete",
                "§cit forever!"
        ));
        inv.setItemStack(47, DungeonMenuItems.stack(
                "§aEssence Guide", Material.REDSTONE_TORCH, ESSENCE_GUIDE_LORE));
        inv.setItemStack(48, DungeonMenuItems.goBack("Dungeon Blacksmith"));
        inv.setItemStack(49, DungeonMenuItems.closeButton());
        inv.setItemStack(50, DungeonMenuItems.stack(
                "§aAdd Uncommon Items", Material.LIME_WOOL,
                "§7Insert all salvageable §aUncommon §7items",
                "§7dropped from mobs in your",
                "§7inventory that have not been",
                "§7modified or upgraded."
        ));
        inv.setItemStack(51, DungeonMenuItems.stack(
                "§aAdd Rare Items", Material.BLUE_WOOL,
                "§7Insert all salvageable §9Rare §7items",
                "§7dropped from mobs in your",
                "§7inventory that have not been",
                "§7modified or upgraded."
        ));
        inv.setItemStack(52, DungeonMenuItems.stack(
                "§aAdd Epic Items", Material.PURPLE_WOOL,
                "§7Insert all salvageable §5Epic §7items",
                "§7dropped from mobs in your",
                "§7inventory that have not been",
                "§7modified or upgraded."
        ));

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            switch (event.getSlot()) {
                case 47 -> {
                    playClick(player);
                    sendEssenceGuide(player);
                }
                case 48 -> {
                    playClick(player);
                    open(player);
                }
                case 49 -> player.closeInventory();
                case 50, 51, 52 -> {
                    player.playSound(Sound.sound(Key.key("block.beacon.deactivate"), Sound.Source.PLAYER, 0.5f, 1.4f));
                    player.sendMessage(text("<gray>No salvageable dungeon items selected."));
                }
                default -> {}
            }
        });

        player.openInventory(inv);
    }

    /** Wiki-matching "Essence Crafting" submenu (Convert to Dungeon Items / Upgrade Items). */
    private static void openEssenceCraftingMenu(SkyblockPlayer player) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Essence Crafting"));
        DungeonMenuItems.fill(inv);

        inv.setItemStack(20, DungeonMenuItems.stack(
                "§aConvert to Dungeon Items", DungeonMenuItems.ICON_UNDEAD_ESSENCE,
                "§7Upgrade regular items to §bDungeon",
                "§bItems §7using §dEssence§7!",
                "",
                "§eClick to view!"
        ));
        inv.setItemStack(24, DungeonMenuItems.stack(
                "§aUpgrade Items", Material.DIAMOND_SWORD,
                "§7Upgrade items using materials and",
                "§dEssence §7to improve their stats!"
        ));
        inv.setItemStack(48, DungeonMenuItems.goBack("Dungeon Blacksmith"));
        inv.setItemStack(49, DungeonMenuItems.closeButton());
        inv.setItemStack(50, DungeonMenuItems.stack(
                "§aEssence Guide", Material.REDSTONE_TORCH, ESSENCE_GUIDE_LORE));

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            switch (event.getSlot()) {
                case 20 -> {
                    playClick(player);
                    player.sendMessage(text("<green>Convert to Dungeon Items <gray>- select a regular item in your inventory to convert it into a Dungeon item using Essence."));
                }
                case 24 -> {
                    playClick(player);
                    player.sendMessage(text("<green>Upgrade Items <gray>- select a dungeon item in your inventory to upgrade it with Essence."));
                    player.sendMessage(text("<gray>Essence crafting is being wired up; use <yellow>/anvil <gray>for reforging and combining in the meantime."));
                }
                case 48 -> {
                    playClick(player);
                    open(player);
                }
                case 49 -> player.closeInventory();
                case 50 -> {
                    playClick(player);
                    sendEssenceGuide(player);
                }
                default -> {}
            }
        });

        player.openInventory(inv);
    }

    /** Wiki-matching "Essence Shop" submenu. */
    private static void openEssenceShopMenu(SkyblockPlayer player) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Essence Shop"));
        DungeonMenuItems.fill(inv);

        inv.setItemStack(20, DungeonMenuItems.stack(
                "§aUndead Essence Shop", DungeonMenuItems.ICON_UNDEAD_ESSENCE,
                "§7Exchange §dUndead Essence§7 for perks",
                "§7and items useful in §cThe Catacombs§7!",
                "",
                "§7Your Undead Essence: §d0",
                "",
                "§eClick to view!"
        ));
        inv.setItemStack(24, DungeonMenuItems.stack(
                "§aWither Essence Shop", DungeonMenuItems.ICON_WITHER_ESSENCE,
                "§7Exchange §dWither Essence§7 for perks",
                "§7and items!",
                "",
                "§7Your Wither Essence: §d0",
                "",
                "§eClick to view!"
        ));
        inv.setItemStack(48, DungeonMenuItems.goBack("Dungeon Blacksmith"));
        inv.setItemStack(49, DungeonMenuItems.closeButton());
        inv.setItemStack(50, DungeonMenuItems.stack(
                "§aEssence Guide", Material.REDSTONE_TORCH, ESSENCE_GUIDE_LORE));

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            switch (event.getSlot()) {
                case 20 -> {
                    playClick(player);
                    player.sendMessage(text("<green>Undead Essence Shop <gray>- exchange Undead Essence for perks and items useful in The Catacombs."));
                }
                case 24 -> {
                    playClick(player);
                    player.sendMessage(text("<green>Wither Essence Shop <gray>- exchange Wither Essence for items and perks."));
                }
                case 48 -> {
                    playClick(player);
                    open(player);
                }
                case 49 -> player.closeInventory();
                case 50 -> {
                    playClick(player);
                    sendEssenceGuide(player);
                }
                default -> {}
            }
        });

        player.openInventory(inv);
    }
}
