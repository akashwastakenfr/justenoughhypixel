package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

import java.util.List;

/**
 * Dark Goggles (RARE), Shadow Goggles (EPIC) and Wither Goggles (EPIC).
 * Base stats from the Hypixel item API: Ability Damage and Intelligence.
 */
public final class DungeonGoggles {

    private DungeonGoggles() {}

    private static SkyblockItem.Builder base(SkyblockItem.Builder builder, String name, double abilityDamage, double intelligence) {
        builder.displayName(name);
        builder.itemType(ItemType.HELMET);
        builder.dungeon(true);
        return builder
                .stat(Stats.ABILITY_DAMAGE, abilityDamage)
                .stat(Stats.INTELLIGENCE, intelligence);
    }

    public static List<ItemDefinition> all() {
        return List.of(new DarkGoggles(), new ShadowGoggles(), new WitherGoggles());
    }

    public static final class DarkGoggles implements ItemDefinition {
        @Override public String getItemId() { return "DARK_GOGGLES"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return base(b, "Dark Goggles", 25, 150);
        }
    }

    public static final class ShadowGoggles implements ItemDefinition {
        @Override public String getItemId() { return "SHADOW_GOGGLES"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return base(b, "Shadow Goggles", 35, 200);
        }
    }

    public static final class WitherGoggles implements ItemDefinition {
        @Override public String getItemId() { return "WITHER_GOGGLES"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return base(b, "Wither Goggles", 45, 300);
        }
    }
}
