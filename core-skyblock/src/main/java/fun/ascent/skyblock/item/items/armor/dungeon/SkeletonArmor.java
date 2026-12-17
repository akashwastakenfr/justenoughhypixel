package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.color.Color;

import java.util.List;

/**
 * Skeleton dungeon armor sets: Grunt (RARE), Soldier (EPIC), Master (LEGENDARY)
 * and Lord (EPIC). Base stats come from the Hypixel item API (0-star tier).
 */
public final class SkeletonArmor {

    private SkeletonArmor() {}

    private static final Color GRUNT_COLOR = new Color(225, 235, 52);
    private static final Color SOLDIER_COLOR = new Color(255, 188, 11);
    private static final Color MASTER_COLOR = new Color(255, 107, 11);
    private static final Color LORD_COLOR = new Color(38, 129, 5);

    private static final String ARROW_5 = "Increases the damage you deal with arrows by <red>5%<gray>.";

    private static SkyblockItem.Builder piece(SkyblockItem.Builder builder, String name, ItemType type, Color color,
                                              double health, double defense, double critChance, double critDamage,
                                              String... description) {
        builder.displayName(name);
        builder.itemType(type);
        builder.dungeon(true);
        builder.armorColor(color);
        if (description.length > 0) builder.description(description);
        return builder
                .stat(Stats.HEALTH, health)
                .stat(Stats.DEFENSE, defense)
                .stat(Stats.CRITICAL_CHANCE, critChance)
                .stat(Stats.CRITICAL_DAMAGE, critDamage);
    }

    private static String[] soldierDesc() {
        return new String[]{
                ARROW_5, " ",
                "<gold>Full Set Bonus: Skeleton Soldier",
                "Increase the damage you deal with arrows by <red>25%<gray>."
        };
    }

    private static String[] masterDesc(boolean chestplate) {
        if (chestplate) {
            return new String[]{
                    ARROW_5, "Your bows don't consume arrows.", " ",
                    "<gold>Full Set Bonus: Skeleton Master",
                    "Increase the damage you deal with arrows by <red>25%<gray>."
            };
        }
        return new String[]{
                ARROW_5, " ",
                "<gold>Full Set Bonus: Skeleton Master",
                "Increase the damage you deal with arrows by <red>25%<gray>."
        };
    }

    private static final String[] LORD_DESC = {
            "<gold>Full Set Bonus: Dungeon Lord",
            "Gains <red>+5 Strength <gray>and <blue>+10 Crit Damage <gray>every",
            "minute spent in the Dungeon."
    };

    public static List<ItemDefinition> all() {
        return List.of(
                new GruntHelmet(), new GruntChestplate(), new GruntLeggings(), new GruntBoots(),
                new SoldierHelmet(), new SoldierChestplate(), new SoldierLeggings(), new SoldierBoots(),
                new MasterHelmet(), new MasterChestplate(), new MasterLeggings(), new MasterBoots(),
                new LordHelmet(), new LordChestplate(), new LordLeggings(), new LordBoots()
        );
    }

    // ── Skeleton Grunt (RARE) ───────────────────────────────────────────
    public static final class GruntHelmet implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_GRUNT_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Grunt Helmet", ItemType.HELMET, GRUNT_COLOR, 14, 33, 0, 15, ARROW_5);
        }
    }
    public static final class GruntChestplate implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_GRUNT_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Grunt Chestplate", ItemType.CHESTPLATE, GRUNT_COLOR, 33, 38, 0, 15, ARROW_5);
        }
    }
    public static final class GruntLeggings implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_GRUNT_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Grunt Leggings", ItemType.LEGGINGS, GRUNT_COLOR, 22, 44, 0, 15, ARROW_5);
        }
    }
    public static final class GruntBoots implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_GRUNT_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Grunt Boots", ItemType.BOOTS, GRUNT_COLOR, 23, 20, 0, 15, ARROW_5);
        }
    }

    // ── Skeleton Soldier (EPIC) ─────────────────────────────────────────
    public static final class SoldierHelmet implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_SOLDIER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Soldier Helmet", ItemType.HELMET, SOLDIER_COLOR, 16, 26, 2, 16, soldierDesc());
        }
    }
    public static final class SoldierChestplate implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_SOLDIER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Soldier Chestplate", ItemType.CHESTPLATE, SOLDIER_COLOR, 26, 42, 2, 17, soldierDesc());
        }
    }
    public static final class SoldierLeggings implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_SOLDIER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Soldier Leggings", ItemType.LEGGINGS, SOLDIER_COLOR, 24, 38, 2, 17, soldierDesc());
        }
    }
    public static final class SoldierBoots implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_SOLDIER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Soldier Boots", ItemType.BOOTS, SOLDIER_COLOR, 14, 22, 2, 17, soldierDesc());
        }
    }

    // ── Skeleton Master (LEGENDARY) ─────────────────────────────────────
    public static final class MasterHelmet implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_MASTER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Master Helmet", ItemType.HELMET, MASTER_COLOR, 16, 26, 2, 22, masterDesc(false));
        }
    }
    public static final class MasterChestplate implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_MASTER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Master Chestplate", ItemType.CHESTPLATE, MASTER_COLOR, 26, 42, 2, 22, masterDesc(true));
        }
    }
    public static final class MasterLeggings implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_MASTER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Master Leggings", ItemType.LEGGINGS, MASTER_COLOR, 24, 38, 2, 22, masterDesc(false));
        }
    }
    public static final class MasterBoots implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_MASTER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Master Boots", ItemType.BOOTS, MASTER_COLOR, 14, 22, 2, 22, masterDesc(false));
        }
    }

    // ── Skeleton Lord (EPIC) ────────────────────────────────────────────
    public static final class LordHelmet implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_LORD_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Lord Helmet", ItemType.HELMET, LORD_COLOR, 16, 32, 1, 19, LORD_DESC);
        }
    }
    public static final class LordChestplate implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_LORD_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Lord Chestplate", ItemType.CHESTPLATE, LORD_COLOR, 26, 52, 1, 19, LORD_DESC);
        }
    }
    public static final class LordLeggings implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_LORD_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Lord Leggings", ItemType.LEGGINGS, LORD_COLOR, 24, 48, 1, 19, LORD_DESC);
        }
    }
    public static final class LordBoots implements ItemDefinition {
        @Override public String getItemId() { return "SKELETON_LORD_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Skeleton Lord Boots", ItemType.BOOTS, LORD_COLOR, 14, 28, 1, 19, LORD_DESC);
        }
    }
}
