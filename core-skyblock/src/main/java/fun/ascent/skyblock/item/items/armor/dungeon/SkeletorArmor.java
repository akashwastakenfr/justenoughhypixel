package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

import java.util.List;

/**
 * Skeletor Armor (Catacombs, LEGENDARY). Base stats from the Hypixel item API:
 * Defense, Health, Crit Chance and Crit Damage per piece.
 */
public final class SkeletorArmor {

    private SkeletorArmor() {}

    private static final String[] DESC = {
            "Each piece grants a <aqua>1 <gray>second cooldown reduction on Bone Plating!",
            " ",
            "<gold>Full Set Bonus: Skeletor",
            "Grants <red>+1 Strength <gray>and <blue>+1 Crit Chance <gray>for every <aqua>10 <gray>Skeletor kills."
    };

    private static SkyblockItem.Builder piece(SkyblockItem.Builder builder, String name, ItemType type,
                                              double health, double defense, double critDamage) {
        builder.displayName(name);
        builder.itemType(type);
        builder.dungeon(true);
        builder.description(DESC);
        return builder
                .stat(Stats.HEALTH, health)
                .stat(Stats.DEFENSE, defense)
                .stat(Stats.CRITICAL_CHANCE, 2)
                .stat(Stats.CRITICAL_DAMAGE, critDamage);
    }

    public static List<ItemDefinition> all() {
        return List.of(new SkeletorHelmet(), new SkeletorChestplate(), new SkeletorLeggings(), new SkeletorBoots());
    }

    public static final class SkeletorHelmet implements ItemDefinition {
        @Override public String getItemId() { return "SKELETOR_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeletor Helmet", ItemType.HELMET, 15, 25, 20);
        }
    }
    public static final class SkeletorChestplate implements ItemDefinition {
        @Override public String getItemId() { return "SKELETOR_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeletor Chestplate", ItemType.CHESTPLATE, 25, 40, 20);
        }
    }
    public static final class SkeletorLeggings implements ItemDefinition {
        @Override public String getItemId() { return "SKELETOR_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeletor Leggings", ItemType.LEGGINGS, 22, 36, 20);
        }
    }
    public static final class SkeletorBoots implements ItemDefinition {
        @Override public String getItemId() { return "SKELETOR_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeletor Boots", ItemType.BOOTS, 13, 20, 20);
        }
    }
}
