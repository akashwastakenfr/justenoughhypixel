package fun.ascent.skyblock.item.items.bows;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

/**
 * Last Breath (Catacombs Floor V legendary bow).
 *
 * <p>Stats come from the Hypixel item data cache: +200 Damage, +180 Strength,
 * +50% Crit Damage. Hits reduce the target's max Defense by 10%, stacking up
 * to 5 times (up to -50%).</p>
 */
public class LastBreath implements ItemDefinition {

    public static final String ID = "LAST_BREATH";

    @Override
    public String getItemId() {
        return ID;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .description("Reduces the <green>Defense <gray>of your target by",
                        "<red>10% <gray>of their max Defense, stacking",
                        "up to <red>5 <gray>times.");
    }
}
