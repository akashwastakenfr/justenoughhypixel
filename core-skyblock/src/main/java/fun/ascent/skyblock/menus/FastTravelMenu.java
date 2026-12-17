package fun.ascent.skyblock.menus;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.common.redis.RedisManager;
import fun.ascent.common.redis.ServerLookup;
import fun.ascent.common.util.ProxyTransfer;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.ProfileManager;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import static fun.ascent.common.StringUtility.text;

/** Fast Travel menu opened from the SkyBlock Menu. */
public class FastTravelMenu extends InventoryGUI {

    private record Destination(String label, String serverPrefix, String targetType, Material icon, String description) {}

    private static final Destination[] DESTINATIONS = {
            new Destination("<green>SkyBlock Hub", "hub-", "hub", Material.GRASS_BLOCK, "<gray>The main SkyBlock Hub island."),
            new Destination("<green>Private Island", "sbi-", "island", Material.BEDROCK, "<gray>Your private SkyBlock island."),
            new Destination("<red>Dungeon Hub", "dh-", "dungeon_hub", Material.NETHER_STAR, "<gray>The Catacombs entrance hub.")
    };

    public FastTravelMenu() {
        super("Fast Travel", InventoryType.CHEST_3_ROW);
    }

    public static void open(SkyblockPlayer player) {
        new FastTravelMenu().open(player);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        int[] slots = {10, 13, 16};
        for (int i = 0; i < DESTINATIONS.length; i++) {
            Destination dest = DESTINATIONS[i];
            final int index = i;
            set(new GUIClickableItem(slots[i]) {
                @Override
                public void run(InventoryPreClickEvent click, Player raw) {
                    if (!(raw instanceof SkyblockPlayer player)) return;
                    String currentType = System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB");
                    if (currentType.equalsIgnoreCase(dest.targetType())) {
                        player.sendMessage(text("<red>You are already at the " + dest.label() + "<red>!"));
                        player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.8f, 1f));
                        return;
                    }
                    String targetServer = switch (dest.serverPrefix()) {
                        case "hub-" -> fun.ascent.common.redis.ServerNames.hub();
                        case "sbi-" -> fun.ascent.common.redis.ServerNames.island();
                        case "dh-" -> fun.ascent.common.redis.ServerNames.dungeonHub();
                        default -> ServerLookup.findAnyByPrefix(dest.serverPrefix());
                    };
                    if (targetServer == null) {
                        player.sendMessage(text("<red>" + dest.label() + " <red>is currently offline!"));
                        return;
                    }
                    String normalized = targetServer;
                    if (player.getActiveProfile() != null) {
                        try {
                            ProfileManager.saveProfile(player.getActiveProfile().profileID);
                        } catch (Exception ignored) {}
                    }
                    if (RedisManager.isInitialized()) {
                        RedisManager.get().setTransferTarget(player.getUuid().toString(), dest.targetType());
                    }
                    player.closeInventory();
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1.2f));
                    player.sendMessage(text("<green>Warping to " + dest.label() + "<green>..."));
                    ProxyTransfer.send(player, normalized);
                }

                @Override
                public ItemStack.Builder getItem(Player p) {
                    return ItemStackCreator.getStack(dest.label(), dest.icon(), 1, dest.description(), "", "<yellow>Click to warp!");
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
