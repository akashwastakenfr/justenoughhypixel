package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

/**
 * Sniper Bow (Catacombs level 10, EPIC bow).
 * Base stats from the Hypixel item API: +94 Damage, +1% Crit Damage.
 * Arrows fly much further and with reduced gravity.
 */
public class SniperBow implements ItemDefinition {

    public static final String ID = "SNIPER_BOW";

    @Override public String getItemId() { return ID; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Sniper Bow");
        builder.itemType(ItemType.BOW);
        builder.dungeon(true);
        builder.description("Allows you to shoot arrows much further!");
        return builder
                .stat(Stats.DAMAGE, 94)
                .stat(Stats.CRITICAL_DAMAGE, 1);
    }
}
