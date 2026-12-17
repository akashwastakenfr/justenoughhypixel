package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;

import java.util.List;

import static fun.ascent.common.StringUtility.text;

/**
 * Necromancer Sword (Catacombs Floor VI, LEGENDARY sword).
 * Stats from the Hypixel item API: +250 Damage, +125 Strength, +125 Defense.
 * Raise Souls stores up to 2 mob souls and summons them to fight (1s cooldown).
 */
public class NecromancerSword implements ItemDefinition {

    public static final String ID = "NECROMANCER_SWORD";

    private static final ItemAbility ABILITY = new ItemAbility(
            "Raise Souls", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Monsters you kill using this item will drop their soul.",
                    "You can click on their souls on the ground using this",
                    "item to absorb them and then spawn them to fight by",
                    "your side. Mana cost is based on the power of the",
                    "monsters you summon. Shift right-click to view and",
                    "remove souls from this item. If your summoned monster",
                    "dies the soul will be removed.",
                    "<dark_gray>Max Souls: <red>2"),
            0, 0, 0, 1
    );

    @Override public String getItemId() { return ID; }

    @Override public ItemAbility ability() { return ABILITY; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Necromancer Sword");
        builder.itemType(ItemType.SWORD);
        builder.dungeon(true);
        return builder
                .stat(Stats.DEFENSE, 125)
                .stat(Stats.DAMAGE, 250)
                .stat(Stats.STRENGTH, 125)
                .ability(ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        // Necromancy soul storage is not wired into this definition yet.
        player.sendActionBar(text("<gray>Raise Souls: <red>No souls stored! <dark_gray>(0/2)"));
    }
}
