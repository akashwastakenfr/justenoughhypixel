package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.color.Color;

import java.util.List;

/**
 * Heavy Armor (RARE) and Super Heavy Armor (EPIC) from the Catacombs.
 * Base stats come from the Hypixel item API; each piece trades Speed for Defense.
 */
public final class HeavyArmor {

    private HeavyArmor() {}

    private static final Color HEAVY_COLOR = new Color(255, 255, 255);
    private static final Color SUPER_HEAVY_COLOR = new Color(230, 230, 230);

    private static final String[] HEAVY_DESC = {
            "<gold>Full Set Bonus: Vindicate",
            "Grants <white>+1 Speed <gray>for every <green>50 Defense <gray>that you have."
    };

    private static final String[] SUPER_HEAVY_DESC = {
            "Each piece reduces the cooldown of <aqua>Seismic Wave <gray>by <green>5s<gray>.",
            " ",
            "<gold>Full Set Bonus: Vindicate",
            "Grants <white>+1 Speed <gray>for every <green>50 Defense <gray>that you have."
    };

    private static SkyblockItem.Builder piece(SkyblockItem.Builder builder, String name, ItemType type,
                                              Color color, double defense, double speed, String[] description) {
        builder.displayName(name);
        builder.itemType(type);
        builder.dungeon(true);
        builder.armorColor(color);
        builder.description(description);
        return builder
                .stat(Stats.DEFENSE, defense)
                .stat(Stats.SPEED, speed);
    }

    public static List<ItemDefinition> all() {
        return List.of(
                new HeavyHelmet(), new HeavyChestplate(), new HeavyLeggings(), new HeavyBoots(),
                new SuperHeavyHelmet(), new SuperHeavyChestplate(), new SuperHeavyLeggings(), new SuperHeavyBoots()
        );
    }

    public static final class HeavyHelmet implements ItemDefinition {
        @Override public String getItemId() { return "HEAVY_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Heavy Helmet", ItemType.HELMET, HEAVY_COLOR, 62, -5, HEAVY_DESC);
        }
    }
    public static final class HeavyChestplate implements ItemDefinition {
        @Override public String getItemId() { return "HEAVY_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Heavy Chestplate", ItemType.CHESTPLATE, HEAVY_COLOR, 112, -5, HEAVY_DESC);
        }
    }
    public static final class HeavyLeggings implements ItemDefinition {
        @Override public String getItemId() { return "HEAVY_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Heavy Leggings", ItemType.LEGGINGS, HEAVY_COLOR, 92, -5, HEAVY_DESC);
        }
    }
    public static final class HeavyBoots implements ItemDefinition {
        @Override public String getItemId() { return "HEAVY_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Heavy Boots", ItemType.BOOTS, HEAVY_COLOR, 57, -5, HEAVY_DESC);
        }
    }

    public static final class SuperHeavyHelmet implements ItemDefinition {
        @Override public String getItemId() { return "SUPER_HEAVY_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Super Heavy Helmet", ItemType.HELMET, SUPER_HEAVY_COLOR, 70, -10, SUPER_HEAVY_DESC);
        }
    }
    public static final class SuperHeavyChestplate implements ItemDefinition {
        @Override public String getItemId() { return "SUPER_HEAVY_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Super Heavy Chestplate", ItemType.CHESTPLATE, SUPER_HEAVY_COLOR, 112, -10, SUPER_HEAVY_DESC);
        }
    }
    public static final class SuperHeavyLeggings implements ItemDefinition {
        @Override public String getItemId() { return "SUPER_HEAVY_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Super Heavy Leggings", ItemType.LEGGINGS, SUPER_HEAVY_COLOR, 98, -10, SUPER_HEAVY_DESC);
        }
    }
    public static final class SuperHeavyBoots implements ItemDefinition {
        @Override public String getItemId() { return "SUPER_HEAVY_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Super Heavy Boots", ItemType.BOOTS, SUPER_HEAVY_COLOR, 63, -10, SUPER_HEAVY_DESC);
        }
    }
}
