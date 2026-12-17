package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

/**
 * Dark Claymore (Catacombs Master Mode Floor VII longsword).
 *
 * <p>Stats, rarity, material, flavor description and combat gemstone slots come
 * from the Hypixel item data cache (API id {@code DARK_CLAYMORE}). The weapon
 * intentionally has no active ability; its identity is raw melee damage:
 * +500 Damage, +100 Strength, +100% Crit Damage and +2 Swing Range.</p>
 */
public class DarkClaymore implements ItemDefinition {

    public static final String ID = "DARK_CLAYMORE";

    @Override
    public String getItemId() {
        return ID;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.dungeon(true);
        return builder;
    }
}
