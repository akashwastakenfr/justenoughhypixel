package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.menus.command.blockGui.AnvilMenu;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import static fun.ascent.common.StringUtility.text;

/** Malik's Catacombs blacksmith menu. */
public final class MalikMenu extends InventoryGUI {

    public MalikMenu() {
        super("Malik's Blacksmith", InventoryType.CHEST_3_ROW);
    }

    public static void open(SkyblockPlayer player) {
        new MalikMenu().open(player);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        set(new GUIClickableItem(10) {
            @Override
            public void run(InventoryPreClickEvent e, Player player) {
                player.closeInventory();
                if (player instanceof SkyblockPlayer sp) {
                    AnvilMenu.open(sp);
                }
            }

            @Override
            public ItemStack.Builder getItem(Player player) {
                return ItemStackCreator.getStack(
                        "<gold>Reforge & Upgrade Items",
                        Material.ANVIL,
                        1,
                        "<gray>Combine items, apply reforge stones,",
                        "<gray>recombobulate and upgrade gear.",
                        "",
                        "<yellow>Click to open the Anvil!"
                );
            }
        });

        set(new GUIClickableItem(12) {
            @Override
            public void run(InventoryPreClickEvent e, Player player) {
                player.sendMessage(text("<gold>[Malik] <gray>Bring me dungeon gear and essence to upgrade it."));
                player.sendMessage(text("<gold>[Malik] <gray>Use <yellow>/anvil <gray>to reforge and combine items."));
                player.playSound(Sound.sound(Key.key("entity.villager.yes"), Sound.Source.PLAYER, 1f, 1f));
            }

            @Override
            public ItemStack.Builder getItem(Player player) {
                return ItemStackCreator.getStack(
                        "<gold>Essence Upgrading",
                        Material.NETHER_STAR,
                        1,
                        "<gray>Upgrade your dungeon items using",
                        "<gray>Wither Essence and Undead Essence.",
                        "",
                        "<yellow>Click for info!"
                );
            }
        });

        set(new GUIClickableItem(14) {
            @Override
            public void run(InventoryPreClickEvent e, Player player) {
                player.sendMessage(text("<gold>[Malik] <gray>Salvaging gives back essence from dungeon items."));
                player.sendMessage(text("<gold>[Malik] <gray>Use <yellow>/anvil <gray>to combine and salvage items."));
                player.playSound(Sound.sound(Key.key("entity.villager.yes"), Sound.Source.PLAYER, 1f, 1f));
            }

            @Override
            public ItemStack.Builder getItem(Player player) {
                return ItemStackCreator.getStack(
                        "<gold>Salvage Items",
                        Material.GRINDSTONE,
                        1,
                        "<gray>Salvage dungeon items into essence.",
                        "",
                        "<yellow>Click for info!"
                );
            }
        });

        set(new GUIClickableItem(16) {
            @Override
            public void run(InventoryPreClickEvent e, Player player) {
                player.sendMessage(text("<gold>[Malik] <gray>Museum donations are not available yet."));
            }

            @Override
            public ItemStack.Builder getItem(Player player) {
                return ItemStackCreator.getStack(
                        "<gold>Museum",
                        Material.BOOKSHELF,
                        1,
                        "<gray>Donate dungeon items to the Museum.",
                        "",
                        "<dark_gray>Coming soon"
                );
            }
        });
    }

    @Override
    public boolean allowHotkeying() {
        return false;
    }

    @Override
    public void onBottomClick(InventoryPreClickEvent e) {
        e.setCancelled(true);
    }
}
