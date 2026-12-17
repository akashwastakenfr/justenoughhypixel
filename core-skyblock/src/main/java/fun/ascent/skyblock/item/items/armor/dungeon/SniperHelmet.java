package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

/**
 * Sniper Helmet (Catacombs, EPIC). Base stats from the Hypixel item API:
 * +100 Health, +10 Defense. Arrows deal more damage the farther they travel.
 */
public class SniperHelmet implements ItemDefinition {

    public static final String ID = "SNIPER_HELMET";

    @Override
    public String getItemId() {
        return ID;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Sniper Helmet");
        builder.itemType(ItemType.HELMET);
        builder.dungeon(true);
        builder.description(
                "Increases the damage your arrows deal by <green>1%",
                "<gray>for every <green>2 <gray>blocks traveled above <green>20 <gray>blocks.");
        return builder
                .stat(Stats.HEALTH, 100)
                .stat(Stats.DEFENSE, 10);
    }
}
