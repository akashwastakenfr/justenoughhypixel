package fun.ascent.skyblock.accessories;

import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Static metadata for a Hypixel-style accessory (talisman / ring / artifact / charm).
 *
 * @param itemId         Hypixel SkyBlock item id, e.g. {@code ZOMBIE_TALISMAN}
 * @param displayName    display name without rarity colour
 * @param material       fallback material used when building the stack directly
 * @param rarity         accessory rarity (drives name colour + Accessory Power)
 * @param family         upgrade line id; only the highest tier in a family is active
 * @param familyTier     tier inside the family (higher wins)
 * @param accessoryPower Accessory Power (formerly Magical Power) granted in the bag
 * @param npcSellPrice   NPC sell price
 * @param stats          stat bonuses granted while active
 * @param lore           description/lore lines (MiniMessage)
 * @param effect         special effect
 * @param effectValue    value attached to {@link #effect}
 */
public record Accessory(
        String itemId,
        String displayName,
        Material material,
        Rarity rarity,
        String family,
        int familyTier,
        int accessoryPower,
        double npcSellPrice,
        Map<Stats, Double> stats,
        List<String> lore,
        AccessoryEffect effect,
        double effectValue
) {

    public Accessory {
        itemId = itemId.toUpperCase(Locale.ROOT);
        Map<Stats, Double> copy = new EnumMap<>(Stats.class);
        if (stats != null) copy.putAll(stats);
        stats = Collections.unmodifiableMap(copy);
        lore = lore == null ? List.of() : List.copyOf(new ArrayList<>(lore));
        effect = effect == null ? AccessoryEffect.NONE : effect;
    }

    public Map<Stats, Double> stats() {
        return stats;
    }
}
