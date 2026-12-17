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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

/** Ophelia's Catacombs shop. */
public final class OpheliaShopMenu {

    private record ShopEntry(String itemId, String display, long price, String... extraLore) {}

    private static final List<ShopEntry> ENTRIES = List.of(
            new ShopEntry("UNDEAD_SWORD", "<gold>Undead Sword", 500, "<gray>Deals +100% damage to Undead mobs."),
            new ShopEntry("ZOMBIE_SWORD", "<gold>Zombie Sword", 100_000, "<gray>A sword with a healing ability."),
            new ShopEntry("ORNATE_ZOMBIE_SWORD", "<gold>Ornate Zombie Sword", 1_000_000, "<gray>An upgraded Zombie Sword."),
            new ShopEntry("FLORID_ZOMBIE_SWORD", "<gold>Florid Zombie Sword", 5_000_000, "<gray>The strongest Zombie Sword."),
            new ShopEntry("TRAINING_WEIGHTS", "<gold>Training Weights", 50_000, "<gray>Right-click to gain +1 Strength."),
            new ShopEntry("REVIVE_STONE", "<gold>Revive Stone", 200_000, "<gray>Revive a fallen teammate."),
            new ShopEntry("SPIRIT_LEAP", "<gold>Spirit Leap", 100_000, "<gray>Teleport to a teammate."),
            new ShopEntry("DEFUSE_KIT", "<gold>Defuse Kit", 50_000, "<gray>Defuse traps in the Catacombs.")
    );

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 17};
    private static final int CLOSE_SLOT = 49;

    private OpheliaShopMenu() {}

    public static void open(Player rawPlayer) {
        if (!(rawPlayer instanceof SkyblockPlayer player)) return;

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, text("<light_purple>Ophelia's Dungeon Shop"));
        ItemStack filler = ItemStack.builder(Material.PURPLE_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);

        inv.setItemStack(4, ItemStackCreator.getStack(
                "<light_purple>Ophelia's Dungeon Shop",
                Material.EMERALD,
                1,
                "<gray>Dungeon equipment and supplies",
                "<gray>to help you survive the Catacombs.",
                "",
                "<gray>Your coins: <gold>" + StringUtility.commaify((int) player.getCoins())
        ).build());

        Map<Integer, ShopEntry> slotMap = new HashMap<>();
        for (int i = 0; i < ENTRIES.size() && i < SLOTS.length; i++) {
            ShopEntry entry = ENTRIES.get(i);
            SkyblockItem item = ItemRegistry.getItem(entry.itemId());
            Material mat = item != null ? item.getMaterial() : Material.BARRIER;
            List<String> lore = new java.util.ArrayList<>();
            lore.addAll(List.of(entry.extraLore()));
            lore.add("");
            lore.add("<gray>Price: <gold>" + StringUtility.commaify((int) entry.price()) + " Coins");
            lore.add(player.getCoins() >= entry.price() ? "<green>Click to buy!" : "<red>Not enough coins!");
            inv.setItemStack(SLOTS[i], ItemStackCreator.getStack(entry.display(), mat, 1, lore).build());
            slotMap.put(SLOTS[i], entry);
        }
        inv.setItemStack(CLOSE_SLOT, ItemStackCreator.getStack("<red>Close", Material.BARRIER, 1).build());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();
            if (slot == CLOSE_SLOT) {
                player.closeInventory();
                return;
            }
            ShopEntry entry = slotMap.get(slot);
            if (entry == null) return;
            if (player.getCoins() < entry.price()) {
                player.sendMessage(text("<red>You don't have enough coins for <yellow>" + entry.itemId() + "<red>!"));
                player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 1f, 1f));
                return;
            }
            SkyblockItem item = ItemRegistry.getItem(entry.itemId());
            if (item == null) {
                player.sendMessage(text("<red>That item is unavailable right now."));
                return;
            }
            player.removeCoins(entry.price());
            ItemStack stack = item.buildItemStack(player);
            if (!player.getInventory().addItemStack(stack)) {
                player.sendMessage(text("<red>Your inventory is full!"));
                player.addCoins(entry.price());
                return;
            }
            player.sendMessage(text("<green>Purchased <yellow>" + item.getDisplayName() + " <gray>for <gold>"
                    + StringUtility.commaify((int) entry.price()) + " Coins<gray>!"));
            player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 1f, 1.3f));
            player.closeInventory();
            open(player);
        });

        player.openInventory(inv);
    }
}
