package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

/**
 * Earthen Blade (item id {@code EARTH_SHARD}, formerly Earth Shard;
 * Catacombs level 19, RARE sword). Base stats from the Hypixel item API:
 * +105 Damage, +73 Defense.
 */
public class EarthenBlade implements ItemDefinition {

    public static final String ID = "EARTH_SHARD";

    @Override public String getItemId() { return ID; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Earthen Blade");
        builder.itemType(ItemType.SWORD);
        builder.dungeon(true);
        builder.description(
                "This shard automatically adapts to its user inside Dungeons,",
                "allowing you to perform your class ability.",
                "Reduces the cooldown of <aqua>Seismic Wave <gray>by <green>2s<gray>.");
        return builder
                .stat(Stats.DEFENSE, 73)
                .stat(Stats.DAMAGE, 105);
    }
}
