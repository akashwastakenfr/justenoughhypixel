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

/** Bags menu opened from the SkyBlock Menu. */
public class BagsMenu extends InventoryGUI {

    private record BagInfo(String name, Material icon, String description, int slots) {}

    private static final BagInfo[] BAGS = {
            new BagInfo("<aqua>Fishing Bag", Material.FISHING_ROD, "<gray>Stores fish, baits and fishing loot.", 27),
            new BagInfo("<light_purple>Potion Bag", Material.POTION, "<gray>Stores potions and God Potions.", 27),
            new BagInfo("<gold>Accessory Bag", Material.CHEST, "<gray>Stores accessories (talismans, rings, artifacts).", 27),
            new BagInfo("<green>Quiver", Material.ARROW, "<gray>Stores arrows for your bow.", 18),
            new BagInfo("<yellow>Sacks", Material.BUNDLE, "<gray>Stores bulk farming and mining materials.", 27)
    };

    public BagsMenu() {
        super("Your Bags", InventoryType.CHEST_3_ROW);
    }

    public static void open(SkyblockPlayer player) {
        new BagsMenu().open((Player) player);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        int[] slots = {10, 11, 12, 13, 14, 15, 16};
        for (int i = 0; i < BAGS.length; i++) {
            BagInfo bag = BAGS[i];
            set(new GUIClickableItem(slots[i]) {
                @Override
                public void run(InventoryPreClickEvent click, Player p) {
                    p.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f));
                    p.sendMessage(text(bag.name() + " <gray>has <white>" + bag.slots() + " <gray>slots. It is currently empty."));
                }

                @Override
                public ItemStack.Builder getItem(Player p) {
                    return ItemStackCreator.getStack(bag.name(), bag.icon(), 1,
                            bag.description(),
                            "",
                            "<gray>Capacity: <white>" + bag.slots() + " slots",
                            "<gray>Stored items: <white>0/" + bag.slots(),
                            "",
                            "<yellow>Click to view!");
                }
            });
        }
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
