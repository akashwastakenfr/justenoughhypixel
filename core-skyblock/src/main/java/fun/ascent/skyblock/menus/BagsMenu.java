package fun.ascent.skyblock.menus;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.accessories.AccessoryBagMenu;
import fun.ascent.skyblock.accessories.AccessoryBagTier;
import fun.ascent.skyblock.accessories.AccessoryManager;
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

    public static final int ACCESSORY_BAG_ENTRY_SLOT = 12;

    private record BagInfo(String id, String name, Material icon, String description, int slots) {}

    private static final BagInfo[] BAGS = {
            new BagInfo("FISHING_BAG", "<aqua>Fishing Bag", Material.FISHING_ROD, "<gray>Stores fish, baits and fishing loot.", 27),
            new BagInfo("POTION_BAG", "<light_purple>Potion Bag", Material.POTION, "<gray>Stores potions and God Potions.", 27),
            new BagInfo("ACCESSORY_BAG", "<gold>Accessory Bag", Material.CHEST, "<gray>Stores accessories (talismans, rings, artifacts).", 3),
            new BagInfo("QUIVER", "<green>Quiver", Material.ARROW, "<gray>Stores arrows for your bow.", 18),
            new BagInfo("SACKS", "<yellow>Sacks", Material.BUNDLE, "<gray>Stores bulk farming and mining materials.", 27)
    };

    public BagsMenu() {
        super("Your Bags", InventoryType.CHEST_3_ROW);
    }

    public static void open(SkyblockPlayer player) {
        if (player == null) return;
        // Make sure accessory effects are live whenever the bags menu is opened.
        AccessoryManager.reapply(player);
        new BagsMenu().open((Player) player);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        int[] slots = {10, 11, 12, 13, 14};
        for (int i = 0; i < BAGS.length; i++) {
            BagInfo bag = BAGS[i];
            final int slot = slots[i];
            set(new GUIClickableItem(slot) {
                @Override
                public void run(InventoryPreClickEvent click, Player p) {
                    p.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f));
                    if (!(p instanceof SkyblockPlayer sp)) return;
                    if ("ACCESSORY_BAG".equals(bag.id())) {
                        // Opens the dedicated Accessory Bag menu; never re-opens BagsMenu.
                        AccessoryBagMenu.open(sp);
                    } else {
                        p.sendMessage(text(bag.name() + " <gray>has <white>" + bag.slots() + " <gray>slots. It is currently empty."));
                    }
                }

                @Override
                public ItemStack.Builder getItem(Player p) {
                    if (!"ACCESSORY_BAG".equals(bag.id())) {
                        return ItemStackCreator.getStack(bag.name(), bag.icon(), 1,
                                bag.description(),
                                "",
                                "<gray>Capacity: <white>" + bag.slots() + " slots",
                                "<gray>Stored items: <white>0/" + bag.slots(),
                                "",
                                "<yellow>Click to view!");
                    }
                    if (!(p instanceof SkyblockPlayer sp)) {
                        return ItemStackCreator.getStack(bag.name(), bag.icon(), 1,
                                bag.description(),
                                "",
                                "<yellow>Click to open!");
                    }
                    AccessoryBagTier tier = AccessoryManager.getTier(sp);
                    int stored = Math.min(AccessoryManager.getBagIds(sp.getUuid()).size(), tier.slots());
                    int power = AccessoryManager.getAccessoryPower(sp.getUuid());
                    return ItemStackCreator.getStack(bag.name(), bag.icon(), 1,
                            bag.description(),
                            "",
                            "<gray>Tier: <yellow>" + tier.displayName(),
                            "<gray>Capacity: <white>" + tier.slots() + " slots",
                            "<gray>Stored items: <white>" + stored + "/" + tier.slots(),
                            "<gray>Accessory Power: <aqua>" + power,
                            "",
                            "<yellow>Click to open!");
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
