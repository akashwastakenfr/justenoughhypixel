package fun.ascent.skyblock.menus;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.text.Component;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

public class EffectsMenu extends InventoryGUI {

    public EffectsMenu() {
        super("Active Effects", InventoryType.CHEST_3_ROW);
    }

    public static void open(SkyblockPlayer player) {
        new EffectsMenu().open((Player) player);
    }

    private static String formatDuration(long millis) {
        if (millis <= 0) return "0s";
        long seconds = millis / 1000L;
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(days).append("d ");
        if (hours > 0) sb.append(hours).append("h ");
        if (minutes > 0) sb.append(minutes).append("m ");
        if (days == 0 && hours == 0) sb.append(secs).append("s");
        return sb.toString().trim();
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        SkyblockPlayer player = (SkyblockPlayer) e.player();
        Map<String, Map<Stats, Double>> effects = player.getActiveStatEffects();
        Map<String, Long> expiries = player.getEffectExpiries();
        long now = System.currentTimeMillis();

        int slot = 10;
        if (effects.containsKey("god_potion")) {
            Map<Stats, Double> bonuses = effects.get("god_potion");
            long expiry = expiries.getOrDefault("god_potion", now);
            long remaining = Math.max(0L, expiry - now);
            List<Component> lore = new ArrayList<>();
            lore.add(text("<gray>Duration: <green>" + formatDuration(remaining)));
            lore.add(Component.empty());
            lore.add(text("<light_purple>Effects:"));
            lore.add(text(" <gray>Jump Boost III"));
            lore.add(text(" <gray>Night Vision"));
            lore.add(text(" <gray>Fire Resistance"));
            lore.add(text(" <gray>Water Breathing"));
            lore.add(Component.empty());
            lore.add(text("<light_purple>Stats:"));
            int shown = 0;
            for (var entry : bonuses.entrySet()) {
                Stats stat = entry.getKey();
                double value = entry.getValue();
                String sign = value > 0 ? "+" : "";
                String val = stat.getStatIntType()
                        ? sign + (int) value + "%"
                        : sign + (int) value;
                lore.add(text(" <gray>" + stat.getStatFormattedDisplay() + ": <aqua>" + val));
                if (++shown >= 12) {
                    lore.add(text(" <dark_gray>...and " + (bonuses.size() - shown) + " more"));
                    break;
                }
            }
            lore.add(Component.empty());
            lore.add(text("<yellow>Click for details!"));
            set(new GUIClickableItem(slot) {
                @Override
                public void run(InventoryPreClickEvent click, Player p) {
                    p.sendMessage(text("<light_purple>God Potion <gray>is active for <green>" + formatDuration(remaining) + "<gray>."));
                    p.sendMessage(text("<gray>Use <yellow>/effects <gray>to view it anytime."));
                }

                @Override
                public ItemStack.Builder getItem(Player p) {
                    return ItemStackCreator.getStack(
                            "<light_purple>God Potion",
                            Material.POTION,
                            1,
                            lore
                    );
                }
            });
            slot = 11;
        }

        for (var entry : effects.entrySet()) {
            if (entry.getKey().equals("god_potion")) continue;
            if (slot > 16) break;
            String id = entry.getKey();
            long expiry = expiries.getOrDefault(id, 0L);
            long remaining = expiry > 0 ? Math.max(0L, expiry - now) : -1;
            String display = id.replace('_', ' ');
            StringBuilder name = new StringBuilder();
            for (String part : display.split(" ")) {
                if (part.isEmpty()) continue;
                name.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(' ');
            }
            List<Component> lore = new ArrayList<>();
            lore.add(text("<gray>Duration: <green>" + (remaining < 0 ? "Active" : formatDuration(remaining))));
            for (var bonus : entry.getValue().entrySet()) {
                double val = bonus.getValue();
                lore.add(text(" <gray>" + bonus.getKey().getStatFormattedDisplay() + ": <aqua>"
                        + (val > 0 ? "+" : "") + (int) val + (bonus.getKey().getStatIntType() ? "%" : "")));
            }
            final int fxSlot = slot++;
            set(new GUIClickableItem(fxSlot) {
                @Override
                public void run(InventoryPreClickEvent click, Player p) {}

                @Override
                public ItemStack.Builder getItem(Player p) {
                    return ItemStackCreator.getStack("<aqua>" + name.toString().trim(), Material.POTION, 1, lore);
                }
            });
        }

        if (slot == 10) {
            set(new GUIClickableItem(13) {
                @Override
                public void run(InventoryPreClickEvent click, Player p) {}

                @Override
                public ItemStack.Builder getItem(Player p) {
                    return ItemStackCreator.getStack(
                            "<gray>No Active Effects",
                            Material.GLASS_BOTTLE,
                            1,
                            "<gray>Drink a God Potion to gain",
                            "<gray>a powerful collection of buffs!"
                    );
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
