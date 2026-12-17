package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

/**
 * Bonzo's Mask (Catacombs Floor I, RARE helmet).
 * Stats from the Hypixel item API: +100 Health, +100 Defense, +100 Intelligence.
 */
public class BonzoMask implements ItemDefinition {

    public static final String ID = "BONZO_MASK";

    @Override
    public String getItemId() {
        return ID;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Bonzo's Mask");
        builder.itemType(ItemType.HELMET);
        builder.dungeon(true);
        builder.description(
                "<gold>Ability: Clownin' Around",
                "Instead of dying, gain damage immunity and",
                "<red>+20 Strength <gray>for <green>3s <gray>and fully replenish",
                "your Health. The cooldown and Strength bonus",
                "improve based on your Dungeoneering level.",
                "<dark_gray>This ability only works in The Catacombs!",
                "<dark_gray>Cooldown: <green>360s");
        return builder
                .stat(Stats.HEALTH, 100)
                .stat(Stats.DEFENSE, 100)
                .stat(Stats.INTELLIGENCE, 100);
    }
}
