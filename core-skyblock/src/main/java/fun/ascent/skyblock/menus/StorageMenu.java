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

/** Storage menu opened from the SkyBlock Menu. */
public class StorageMenu extends InventoryGUI {

    public StorageMenu() {
        super("Storage", InventoryType.CHEST_3_ROW);
    }

    public static void open(SkyblockPlayer player) {
        new StorageMenu().open((Player) player);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        set(new GUIClickableItem(11) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                p.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f));
                p.sendMessage(text("<green>Storage <gray>- Page <white>1/1 <gray>(empty)"));
                p.sendMessage(text("<gray>Store items you want to access from anywhere."));
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<green>Storage Pages", Material.CHEST, 1,
                        "<gray>Backpack pages that store extra items",
                        "<gray>and can be accessed from anywhere.",
                        "",
                        "<gray>Pages unlocked: <yellow>1/9",
                        "",
                        "<yellow>Click to view!");
            }
        });

        set(new GUIClickableItem(15) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                p.playSound(Sound.sound(Key.key("block.end_chest.open"), Sound.Source.PLAYER, 0.8f, 1f));
                p.sendMessage(text("<green>Backpack <gray>(empty)"));
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<gold>Backpack", Material.BUNDLE, 1,
                        "<gray>Your backpack is currently empty.",
                        "",
                        "<yellow>Click to open!");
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
