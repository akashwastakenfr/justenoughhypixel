package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

/**
 * Fel Sword (Catacombs level 20, EPIC sword).
 * Stats from the Hypixel item API: +190 Damage, +135 Strength.
 */
public class FelSword implements ItemDefinition {

    public static final String ID = "FEL_SWORD";

    @Override public String getItemId() { return ID; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Fel Sword");
        builder.itemType(ItemType.SWORD);
        builder.dungeon(true);
        builder.description(
                "Every <green>100 Kills <gray>with this sword grants <red>+1 Weapon Damage<gray>,",
                "up to <red>100 <gray>extra.",
                "<dark_gray>Current Kills: <red>0 <dark_gray>(<red>+0 Damage<dark_gray>)",
                " ",
                "<gold>Dungeon Healer Bonuses:",
                "<gray>- Increases healing from your Healing Circle by <green>10%<gray>.",
                "<gray>- Reduces the cooldown of your Wish ultimate by <green>10 <gray>seconds.",
                "Right-click to use Class Ability!");
        return builder
                .stat(Stats.DAMAGE, 190)
                .stat(Stats.STRENGTH, 135);
    }
}
