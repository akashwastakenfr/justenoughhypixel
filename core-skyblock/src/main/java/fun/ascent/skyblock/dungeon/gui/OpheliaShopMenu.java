package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.common.StringUtility;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.item.SkyblockItem;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static fun.ascent.common.StringUtility.text;

/**
 * Ophelia's shop, matching the current Hypixel "Ophelia" chest GUI layout.
 */
public final class OpheliaShopMenu {

    private record ShopEntry(int slot, String itemId, String display, Material material, int amount,
                             long price, List<String> lore) {}

    private static final List<ShopEntry> ENTRIES = List.of(
            new ShopEntry(10, "DUNGEON_POTION_1", "<white>Dungeon I Potion", Material.POTION, 1, 5_000,
                    List.of("<gray>Grants several dungeon potion effects", "<gray>for <green>20 minutes<gray>.")),
            new ShopEntry(11, "DUNGEON_POTION_2", "<white>Dungeon II Potion", Material.POTION, 1, 10_000,
                    List.of("<gray>Grants stronger dungeon potion", "<gray>effects for <green>40 minutes<gray>.")),
            new ShopEntry(12, "DUNGEON_POTION_3", "<green>Dungeon III Potion", Material.POTION, 1, 15_000,
                    List.of("<gray>Grants stronger dungeon potion", "<gray>effects for <green>40 minutes<gray>.")),
            new ShopEntry(13, "DUNGEON_POTION_4", "<green>Dungeon IV Potion", Material.POTION, 1, 20_000,
                    List.of("<gray>Grants stronger dungeon potion", "<gray>effects for <green>40 minutes<gray>.")),
            new ShopEntry(14, "DUNGEON_POTION_5", "<blue>Dungeon V Potion", Material.POTION, 1, 25_000,
                    List.of("<gray>Grants stronger dungeon potion", "<gray>effects for <green>40 minutes<gray>.")),
            new ShopEntry(15, "DUNGEON_POTION_6", "<blue>Dungeon VI Potion", Material.POTION, 1, 30_000,
                    List.of("<gray>Grants stronger dungeon potion", "<gray>effects for <green>40 minutes<gray>.")),
            new ShopEntry(16, "DUNGEON_POTION_7", "<dark_purple>Dungeon VII Potion", Material.POTION, 1, 35_000,
                    List.of("<gray>Grants the strongest dungeon potion", "<gray>effects for <green>40 minutes<gray>.")),

            new ShopEntry(19, "SUPER_CLEAVER", "<blue>Super Cleaver", Material.IRON_SWORD, 1, 80_000,
                    List.of("<gray>A powerful cleaver for Berserks.")),
            new ShopEntry(20, "HYPER_CLEAVER", "<dark_purple>Hyper Cleaver", Material.DIAMOND_SWORD, 1, 800_000,
                    List.of("<gray>An upgraded cleaver.")),
            new ShopEntry(21, "GIANT_CLEAVER", "<gold>Giant Cleaver", Material.NETHERITE_SWORD, 1, 5_000_000,
                    List.of("<gray>The strongest cleaver.")),
            new ShopEntry(22, "UNDEAD_BOW", "<blue>Undead Bow", Material.BOW, 1, 80_000,
                    List.of("<gray>Deals <green>+100% <gray>damage to Undead mobs.")),
            new ShopEntry(23, "SUPER_UNDEAD_BOW", "<dark_purple>Super Undead Bow", Material.BOW, 1, 800_000,
                    List.of("<gray>An upgraded Undead Bow.")),
            new ShopEntry(24, "DEATH_BOW", "<dark_purple>Death Bow", Material.BOW, 1, 5_000_000,
                    List.of("<gray>A deadly bow for Archers.")),
            new ShopEntry(25, "FLINT_ARROW", "<white>Flint Arrow", Material.ARROW, 1, 5,
                    List.of("<gray>Damage: <red>+1")),

            new ShopEntry(28, "DARK_GOGGLES", "<blue>Dark Goggles", Material.LEATHER_HELMET, 1, 80_000,
                    List.of("<gray>Intelligence: <aqua>+150", "<gray>Ability Damage: <red>+25%")),
            new ShopEntry(29, "SHADOW_GOGGLES", "<dark_purple>Shadow Goggles", Material.LEATHER_HELMET, 1, 800_000,
                    List.of("<gray>An upgraded pair of Dark Goggles.")),
            new ShopEntry(30, "WITHER_GOGGLES", "<dark_purple>Wither Goggles", Material.LEATHER_HELMET, 1, 5_000_000,
                    List.of("<gray>Goggles infused with Wither power.")),
            new ShopEntry(31, "MENDER_HELMET", "<blue>Mender Helmet", Material.GOLDEN_HELMET, 1, 80_000,
                    List.of("<gray>Health: <red>+80", "<gray>Grants <green>+50 Mending <gray>in Dungeons.")),
            new ShopEntry(32, "MENDER_FEDORA", "<dark_purple>Mender Fedora", Material.GOLDEN_HELMET, 1, 800_000,
                    List.of("<gray>An upgraded Mender Helmet.")),
            new ShopEntry(33, "MENDER_CROWN", "<dark_purple>Mender Crown", Material.GOLDEN_HELMET, 1, 5_000_000,
                    List.of("<gray>The strongest Mender helmet.")),
            new ShopEntry(34, "SUPERBOOM_TNT", "<blue>Superboom TNT", Material.TNT, 1, 3_000,
                    List.of("<gray>Blows up cracked brick walls and crypts", "<gray>in Dungeons.")),

            new ShopEntry(37, "STONE_CHESTPLATE", "<blue>Stone Chestplate", Material.CHAINMAIL_CHESTPLATE, 1, 80_000,
                    List.of("<gray>Defense: <green>+130")),
            new ShopEntry(38, "METAL_CHESTPLATE", "<dark_purple>Metal Chestplate", Material.IRON_CHESTPLATE, 1, 800_000,
                    List.of("<gray>An upgraded Stone Chestplate.")),
            new ShopEntry(39, "STEEL_CHESTPLATE", "<dark_purple>Steel Chestplate", Material.NETHERITE_CHESTPLATE, 1, 5_000_000,
                    List.of("<gray>The strongest dungeon chestplate.")),
            new ShopEntry(40, "DUNGEONBREAKER", "<red>Dungeonbreaker", Material.DIAMOND_PICKAXE, 1, 500_000,
                    List.of("<gray>A tool able to break dungeon walls."))
    );

    private static final int SELL_SLOT = 49;
    private static final int QUIVER_SLOT = 50;
    private static final int CONFIRM_SLOT = 51;
    private static final Set<UUID> SHOP_CONFIRMATIONS = new HashSet<>();

    private OpheliaShopMenu() {}

    public static void open(Player rawPlayer) {
        if (!(rawPlayer instanceof SkyblockPlayer player)) return;

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Ophelia"));
        ItemStack filler = ItemStack.builder(Material.BLACK_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);

        Map<Integer, ShopEntry> slotMap = new HashMap<>();
        for (ShopEntry entry : ENTRIES) {
            List<String> lore = new ArrayList<>(entry.lore());
            lore.add("");
            lore.add("<gray>Cost:");
            lore.add("<gold>" + StringUtility.commaify((int) entry.price()) + " Coins");
            lore.add("");
            lore.add("<yellow>Click to trade!");
            Material displayMaterial = entry.material();
            SkyblockItem registered = ItemRegistry.getItem(entry.itemId());
            if (registered != null && registered.getMaterial() != null
                    && entry.itemId().equalsIgnoreCase(registered.getItemId())) {
                displayMaterial = registered.getMaterial();
            }
            inv.setItemStack(entry.slot(), ItemStackCreator.getStack(entry.display(), displayMaterial, entry.amount(), lore).build());
            slotMap.put(entry.slot(), entry);
        }

        inv.setItemStack(SELL_SLOT, ItemStackCreator.getStack(
                "<green>Sell Item", Material.HOPPER, 1,
                "<gray>Click items in your inventory to sell",
                "<gray>them to this shop!"
        ).build());
        inv.setItemStack(QUIVER_SLOT, ItemStackCreator.getStack(
                "<green>Fill your Quiver", Material.ARROW, 1,
                "<gray>Time is money! Save a few clicks by",
                "<gray>filling up your quiver."
        ).build());
        boolean confirm = SHOP_CONFIRMATIONS.contains(player.getUuid());
        inv.setItemStack(CONFIRM_SLOT, ItemStackCreator.getStack(
                "<green>Shop Confirmations", Material.LIME_DYE, 1,
                "<gray>Confirm when purchasing items worth",
                "<gray>at least a million coins.",
                "",
                confirm ? "<green>Currently: Enabled" : "<red>Currently: Disabled",
                "<yellow>Click to toggle!"
        ).build());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();

            if (slot == SELL_SLOT) {
                player.sendMessage(text("<green>Click items in your inventory to sell them to this shop!"));
                return;
            }
            if (slot == QUIVER_SLOT) {
                player.sendMessage(text("<green>Your quiver is full!"));
                return;
            }
            if (slot == CONFIRM_SLOT) {
                if (!SHOP_CONFIRMATIONS.remove(player.getUuid())) SHOP_CONFIRMATIONS.add(player.getUuid());
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                open(player);
                return;
            }

            ShopEntry entry = slotMap.get(slot);
            if (entry == null) return;
            if (player.getCoins() < entry.price()) {
                player.sendMessage(text("<red>You don't have enough coins for " + entry.display() + "<red>!"));
                player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 1f, 1f));
                return;
            }

            ItemStack stack = buildPurchasedStack(player, entry);
            if (stack == null) {
                player.sendMessage(text("<red>That item is unavailable right now."));
                return;
            }
            if (!player.getInventory().addItemStack(stack)) {
                player.sendMessage(text("<red>Your inventory is full!"));
                return;
            }
            player.removeCoins(entry.price());
            player.sendMessage(text("<green>Purchased " + entry.display() + " <gray>for <gold>"
                    + StringUtility.commaify((int) entry.price()) + " Coins<gray>!"));
            player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 1f, 1.3f));
            open(player);
        });

        player.openInventory(inv);
    }

    private static ItemStack buildPurchasedStack(SkyblockPlayer player, ShopEntry entry) {
        SkyblockItem item = ItemRegistry.getItem(entry.itemId());
        if (item != null && item.getMaterial() != null && entry.itemId().equalsIgnoreCase(item.getItemId())) {
            ItemStack stack = item.buildItemStack(player);
            return entry.amount() > 1 ? stack.withAmount(entry.amount()) : stack;
        }
        List<String> lore = new ArrayList<>(entry.lore());
        return ItemStackCreator.getStack(entry.display(), entry.material(), entry.amount(), lore).build();
    }
}
