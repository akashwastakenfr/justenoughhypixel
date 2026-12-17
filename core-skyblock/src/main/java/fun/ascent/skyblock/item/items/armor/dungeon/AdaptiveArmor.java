package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.gemstone.GemstoneSlot;
import fun.ascent.skyblock.item.gemstone.GemstoneSlotType;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.color.Color;

import java.util.List;

/**
 * Adaptive Armor (Catacombs Floor III, EPIC). Stats from the Hypixel item API;
 * each piece has one Defensive gemstone slot and adapts to the player's dungeon class.
 */
public final class AdaptiveArmor {

    private AdaptiveArmor() {}

    private static final Color COLOR = new Color(191, 188, 178);

    private static SkyblockItem.Builder base(SkyblockItem.Builder builder, String name, ItemType type,
                                              double health, double defense) {
        builder.displayName(name);
        builder.itemType(type);
        builder.dungeon(true);
        builder.armorColor(COLOR);
        builder.description(
                "Grants additional bonuses based on your selected dungeon class!",
                "<aqua>Berserk<gray>: <red>+20 Strength",
                "<aqua>Healer<gray>: <green>+5 Mending <gray>and <red>+40 Health",
                "<aqua>Mage<gray>: <aqua>+50 Intelligence",
                "<aqua>Tank<gray>: <green>+30 Defense <gray>and reduces damage taken by <aqua>5%",
                "<gray>for each piece equipped if hit by the same monster within <yellow>10s",
                "<aqua>Archer<gray>: <blue>+5 Crit Chance <gray>and <blue>+15 Crit Damage",
                " ",
                "<gold>Full Set Bonus: Efficient training",
                "Every <aqua>5 <gray>Catacombs levels, this armor piece gains <green>+2% <gray>stats.");
        return builder
                .stat(Stats.HEALTH, health)
                .stat(Stats.DEFENSE, defense)
                .stat(Stats.STRENGTH, 15)
                .stat(Stats.INTELLIGENCE, 15);
    }

    public static List<ItemDefinition> all() {
        return List.of(
                new AdaptiveHelmet(),
                new AdaptiveChestplate(),
                new AdaptiveLeggings(),
                new AdaptiveBoots()
        );
    }

    public static final class AdaptiveHelmet implements ItemDefinition {
        @Override public String getItemId() { return "ADAPTIVE_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            return base(builder, "Adaptive Helmet", ItemType.HELMET, 110, 50);
        }
    }

    public static final class AdaptiveChestplate implements ItemDefinition {
        @Override public String getItemId() { return "ADAPTIVE_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            return base(builder, "Adaptive Chestplate", ItemType.CHESTPLATE, 170, 85);
        }
    }

    public static final class AdaptiveLeggings implements ItemDefinition {
        @Override public String getItemId() { return "ADAPTIVE_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            return base(builder, "Adaptive Leggings", ItemType.LEGGINGS, 145, 65);
        }
    }

    public static final class AdaptiveBoots implements ItemDefinition {
        @Override public String getItemId() { return "ADAPTIVE_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            return base(builder, "Adaptive Boots", ItemType.BOOTS, 90, 45);
        }
    }
}
