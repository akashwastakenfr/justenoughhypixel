package fun.ascent.skyblock.menus;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import static fun.ascent.common.StringUtility.text;

/** Pets menu opened from the SkyBlock Menu. */
public class PetsMenu extends InventoryGUI {

    public PetsMenu() {
        super("Pets", InventoryType.CHEST_3_ROW);
    }

    public static void open(SkyblockPlayer player) {
        new PetsMenu().open((Player) player);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        set(new GUIClickableItem(11) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                p.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1f));
                p.sendMessage(text("<green>Pets <gray>- No active pet selected."));
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<green>Active Pet", Material.BONE, 1,
                        "<gray>Selected pet: <red>None",
                        "",
                        "<gray>Equip a pet to gain bonus stats",
                        "<gray>and abilities while playing.",
                        "",
                        "<yellow>Click to view!");
            }
        });

        set(new GUIClickableItem(13) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                p.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f));
                p.sendMessage(text("<green>Pet Collection <gray>- <white>0 pets collected."));
                p.sendMessage(text("<gray>Obtain pets from crafting, events, and the Pet Shop."));
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<gold>Pet Collection", Material.BOOK, 1,
                        "<gray>View all pets you have collected.",
                        "",
                        "<gray>Collected: <yellow>0",
                        "",
                        "<yellow>Click to view!");
            }
        });

        set(new GUIClickableItem(15) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                p.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f));
                p.sendMessage(text("<gold>Pet Shop <gray>- Visit Kat in the Hub to buy pets!"));
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<aqua>Pet Shop", Material.EMERALD, 1,
                        "<gray>Buy new pets and pet items.",
                        "",
                        "<yellow>Click for info!");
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
