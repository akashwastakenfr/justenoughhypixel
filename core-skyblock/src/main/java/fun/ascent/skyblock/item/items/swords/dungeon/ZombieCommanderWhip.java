package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

/**
 * Zombie Commander Whip (Catacombs level 18, LEGENDARY sword in the current
 * Hypixel item API). Base stats: +65 Damage, +5 Strength.
 */
public class ZombieCommanderWhip implements ItemDefinition {

    public static final String ID = "ZOMBIE_COMMANDER_WHIP";

    @Override public String getItemId() { return ID; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Zombie Commander Whip");
        builder.itemType(ItemType.SWORD);
        builder.dungeon(true);
        builder.description(
                "<gold>Ability: Commander Whip",
                "Every <green>1 Zombie <gray>killed during a dungeon run by this",
                "weapon gives the wielder <red>+1 Strength<gray>.",
                "<dark_gray>Zombies Killed: <red>0",
                "<dark_gray>Bonus Strength: <red>0");
        return builder
                .stat(Stats.DAMAGE, 65)
                .stat(Stats.STRENGTH, 5);
    }
}
