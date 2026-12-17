package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.gemstone.GemstoneSlot;
import fun.ascent.skyblock.item.gemstone.GemstoneSlotType;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

/**
 * Adaptive Blade (Catacombs Floor II, EPIC sword).
 * Stats from the Hypixel item API: +170 Damage and one Defensive gemstone slot.
 * Inside Dungeons it grants class-specific bonuses.
 */
public class AdaptiveBlade implements ItemDefinition {

    public static final String ID = "STONE_BLADE";

    @Override public String getItemId() { return ID; }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        builder.displayName("Adaptive Blade");
        builder.itemType(ItemType.SWORD);
        builder.dungeon(true);
        builder.description(
                "Weapon created by Scarf, it automatically adapts to",
                "its user inside Dungeons.",
                "<red>Berserk<gray>: <red>+10 Damage<gray>, <red>+75 Strength<gray>, <white>+10 Speed",
                "<green>Healer<gray>: <green>+10 Mending <gray>& tethered players and players within",
                "<gray>10 blocks are healed for <green>33% <gray>of your Life Steal,",
                "Syphon and Vampirism healing.",
                "<aqua>Mage<gray>: <aqua>+100 Intelligence<gray>, <red>+10 Damage <gray>& melee attacks",
                "restore <aqua>25% <gray>additional mana.",
                "<yellow>Tank<gray>: <green>+100 Defense<gray>, <dark_red>+5 Vitality<gray>, <white>+5 True Defense",
                "<blue>Archer<gray>: Your melee attacks cause enemies to take <blue>10%",
                "<gray>more damage from your arrows for <green>5 <gray>seconds.",
                "Right-click to use your class ability!");
        return builder.stat(Stats.DAMAGE, 170);
    }
}
