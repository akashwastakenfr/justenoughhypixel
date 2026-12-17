package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

/**
 * Soulstealer Bow (item id {@code CRYPT_BOW}, Catacombs level 5, RARE bow).
 * Base stats from the Hypixel item API: +50 Strength, +157 Intelligence, no
 * base Damage. Replaces arrows with exploding wither skulls.
 */
public class SoulstealerBow implements ItemDefinition {

    public static final String ID = "CRYPT_BOW";

    @Override public String getItemId() { return ID; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Soulstealer Bow");
        builder.itemType(ItemType.BOW);
        builder.dungeon(true);
        builder.description("Replaces the arrows that you shoot with exploding wither skulls!");
        return builder
                .stat(Stats.STRENGTH, 50)
                .stat(Stats.INTELLIGENCE, 157);
    }
}
