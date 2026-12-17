package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.color.Color;

import java.util.List;

/**
 * Bouncy Armor (Catacombs, RARE). Base stats from the Hypixel item API:
 * Health + Crit Chance per piece; full set bounces arrows to another target.
 */
public final class BouncyArmor {

    private BouncyArmor() {}

    private static final Color COLOR = new Color(173, 255, 47);

    private static final String[] DESC = {
            "<gold>Full Set Bonus: Bouncing Arrow",
            "Your arrows have a <yellow>25% <gray>chance to bounce to another",
            "target after it hits something."
    };

    private static SkyblockItem.Builder piece(SkyblockItem.Builder builder, String name, ItemType type,
                                              double health) {
        builder.displayName(name);
        builder.itemType(type);
        builder.dungeon(true);
        builder.armorColor(COLOR);
        builder.description(DESC);
        return builder
                .stat(Stats.HEALTH, health)
                .stat(Stats.CRITICAL_CHANCE, 5);
    }

    public static List<ItemDefinition> all() {
        return List.of(new BouncyHelmet(), new BouncyChestplate(), new BouncyLeggings(), new BouncyBoots());
    }

    public static final class BouncyHelmet implements ItemDefinition {
        @Override public String getItemId() { return "BOUNCY_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Bouncy Helmet", ItemType.HELMET, 65);
        }
    }
    public static final class BouncyChestplate implements ItemDefinition {
        @Override public String getItemId() { return "BOUNCY_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Bouncy Chestplate", ItemType.CHESTPLATE, 120);
        }
    }
    public static final class BouncyLeggings implements ItemDefinition {
        @Override public String getItemId() { return "BOUNCY_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Bouncy Leggings", ItemType.LEGGINGS, 105);
        }
    }
    public static final class BouncyBoots implements ItemDefinition {
        @Override public String getItemId() { return "BOUNCY_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Bouncy Boots", ItemType.BOOTS, 55);
        }
    }
}
