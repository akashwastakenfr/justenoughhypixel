package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

/**
 * Conjuring (Hypixel item id {@code CONJURING_SWORD}, Withermancer drop).
 *
 * <p>Base Floor I stats from the API tiered table: +68 Damage, +36 Strength,
 * +85 Intelligence. Passive: reduces the Guided Sheep cooldown by 5 seconds
 * and stops sheep from spawning randomly while held inside the Catacombs.</p>
 */
public class Conjuring implements ItemDefinition {

    public static final String ID = "CONJURING_SWORD";

    @Override
    public String getItemId() {
        return ID;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .stat(Stats.DAMAGE, 68)
                .stat(Stats.STRENGTH, 36)
                .stat(Stats.INTELLIGENCE, 85)
                .description("Reduces the cooldown of Guided Sheep by <green>5s <gray>and",
                        "prevents Guided Sheep from spawning randomly while held.");
    }
}
