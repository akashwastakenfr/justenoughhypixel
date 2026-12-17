package fun.ascent.skyblock.menus;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.calendar.Calendar;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static fun.ascent.common.StringUtility.text;

/** Calendar and Events menu opened from the SkyBlock Menu. */
public class CalendarMenu extends InventoryGUI {

    public CalendarMenu() {
        super("Calendar and Events", InventoryType.CHEST_3_ROW);
    }

    public static void open(SkyblockPlayer player) {
        new CalendarMenu().open((Player) player);
    }

    private static String pretty(String enumName) {
        StringBuilder sb = new StringBuilder();
        for (String part : enumName.toLowerCase().split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        Calendar.SkyBlockTime time = Calendar.getCurrentTime();
        List<String> dateLore = new ArrayList<>();
        if (time != null) {
            dateLore.add("<gray>Date: <green>" + time.getMonthName() + " " + time.getOrdinalDay() + ", Year " + time.year);
            dateLore.add("<gray>Time: <yellow>" + time.getHourFormatted());
            dateLore.add("<gray>Day: <aqua>" + time.getDayName());
            dateLore.add("");
            dateLore.add("<gray>SkyBlock time runs 20x faster than real time.");
        } else {
            dateLore.add("<gray>Calendar is still loading...");
        }
        set(new GUIClickableItem(10) {
            @Override
            public void run(InventoryPreClickEvent click, Player player) {
                if (player instanceof SkyblockPlayer sp) {
                    sp.playSound(net.kyori.adventure.sound.Sound.sound(
                            net.kyori.adventure.key.Key.key("ui.button.click"),
                            net.kyori.adventure.sound.Sound.Source.PLAYER, 1f, 1.2f));
                }
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<green>SkyBlock Calendar", Material.CLOCK, 1, dateLore);
            }
        });

        Set<Calendar.SkyBlockEvent> activeTemp = Set.of();
        try {
            activeTemp = Calendar.getActiveEvents();
        } catch (Exception ignored) {}
        final Set<Calendar.SkyBlockEvent> active = activeTemp;
        List<String> eventLore = new ArrayList<>();
        if (active.isEmpty()) {
            eventLore.add("<gray>No active events right now.");
        } else {
            for (Calendar.SkyBlockEvent event : active) {
                eventLore.add("<yellow>• <green>" + pretty(event.name()));
            }
        }
        eventLore.add("");
        eventLore.add("<gray>Events change throughout the SkyBlock year.");
        final List<String> finalEventLore = new ArrayList<>(eventLore);
        set(new GUIClickableItem(13) {
            @Override
            public void run(InventoryPreClickEvent click, Player player) {
                if (player instanceof SkyblockPlayer sp) {
                    sp.sendMessage(text("<green>Active Events: <yellow>" + (active.isEmpty() ? "None" : active.size())));
                }
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<gold>Active Events", Material.FIREWORK_STAR, 1, finalEventLore);
            }
        });

        set(new GUIClickableItem(16) {
            @Override
            public void run(InventoryPreClickEvent click, Player player) {
                if (player instanceof SkyblockPlayer sp) {
                    sp.sendMessage(text("<gray>Use <yellow>/calendar <gray>to view upcoming events."));
                }
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<aqua>Upcoming Events", Material.BOOK, 1,
                        "<gray>Events include Dark Auction, Jacob's Contest,",
                        "<gray>Spooky Festival, Travelling Zoo, Season of Jerry,",
                        "<gray>New Year Celebration, and more!");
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
