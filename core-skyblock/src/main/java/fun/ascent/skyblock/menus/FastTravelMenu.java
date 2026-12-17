package fun.ascent.skyblock.menus;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.world.ServerTeleport;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import static fun.ascent.common.StringUtility.text;

/** Fast Travel menu opened from the SkyBlock Menu. */
public class FastTravelMenu extends InventoryGUI {

    private record DestinationEntry(String label, ServerTeleport.Destination destination, Material icon, String description) {}

    private static final DestinationEntry[] DESTINATIONS = {
            new DestinationEntry("<green>SkyBlock Hub", ServerTeleport.Destination.HUB, Material.GRASS_BLOCK, "<gray>The main SkyBlock Hub island."),
            new DestinationEntry("<green>Private Island", ServerTeleport.Destination.ISLAND, Material.BEDROCK, "<gray>Your private SkyBlock island."),
            new DestinationEntry("<red>Dungeon Hub", ServerTeleport.Destination.DUNGEON_HUB, Material.NETHER_STAR, "<gray>The Catacombs entrance hub.")
    };

    public FastTravelMenu() {
        super("Fast Travel", InventoryType.CHEST_3_ROW);
    }

    public static void open(SkyblockPlayer player) {
        new FastTravelMenu().open((Player) player);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        int[] slots = {10, 13, 16};
        for (int i = 0; i < DESTINATIONS.length; i++) {
            DestinationEntry entry = DESTINATIONS[i];
            set(new GUIClickableItem(slots[i]) {
                @Override
                public void run(InventoryPreClickEvent click, Player raw) {
                    if (!(raw instanceof SkyblockPlayer player)) return;
                    player.closeInventory();
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1.2f));
                    ServerTeleport.warp(player, entry.destination());
                }

                @Override
                public ItemStack.Builder getItem(Player p) {
                    String action = ServerTeleport.isCurrentServer(entry.destination())
                            ? "<yellow>Click to teleport to spawn!"
                            : "<yellow>Click to warp!";
                    return ItemStackCreator.getStack(entry.label(), entry.icon(), 1, entry.description(), "", action);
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
