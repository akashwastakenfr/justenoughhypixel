package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.color.Color;

import java.util.List;

/**
 * Zombie dungeon armor sets: Soldier, Knight, Commander and Lord (all EPIC).
 * Base stats come from the Hypixel item API (0-star tier).
 */
public final class ZombieArmor {

    private ZombieArmor() {}

    private static final Color SOLDIER_COLOR = new Color(208, 127, 0);
    private static final Color COMMANDER_COLOR = new Color(213, 18, 48);
    private static final Color LORD_COLOR = new Color(155, 1, 193);

    private static final String[] SOLDIER_DESC = {
            "<gold>Full Set Bonus: Shoal",
            "Gain <green>+30 Defense <gray>for each Zombie Soldier Set",
            "within <green>30 <gray>blocks."
    };
    private static final String[] KNIGHT_DESC = {
            "<gold>Full Set Bonus: Zombie Knight",
            "Gains <green>+50 Defense <gray>when used with the",
            "Zombie Knight Sword."
    };
    private static final String[] COMMANDER_DESC = {
            "<gold>Full Set Bonus: Training",
            "Every <aqua>50 Zombies killed <gray>gives the wearer",
            "<red>+5 Health <gray>while wearing the set.",
            "Max 500."
    };
    private static final String[] LORD_DESC = {
            "<gold>Full Set Bonus: Dungeon Lord",
            "Gains <red>+10 Strength <gray>and <green>+10 Defense <gray>every",
            "minute spent in the Dungeon."
    };

    private static SkyblockItem.Builder piece(SkyblockItem.Builder builder, String name, ItemType type, Color color,
                                              double health, double defense, double strength, double intelligence,
                                              double speed, String[] description) {
        builder.displayName(name);
        builder.itemType(type);
        builder.dungeon(true);
        if (color != null) builder.armorColor(color);
        builder.description(description);
        return builder
                .stat(Stats.HEALTH, health)
                .stat(Stats.DEFENSE, defense)
                .stat(Stats.STRENGTH, strength)
                .stat(Stats.INTELLIGENCE, intelligence)
                .stat(Stats.SPEED, speed);
    }

    public static List<ItemDefinition> all() {
        return List.of(
                new SoldierHelmet(), new SoldierChestplate(), new SoldierLeggings(), new SoldierBoots(),
                new KnightHelmet(), new KnightChestplate(), new KnightLeggings(), new KnightBoots(),
                new CommanderHelmet(), new CommanderChestplate(), new CommanderLeggings(), new CommanderBoots(),
                new LordHelmet(), new LordChestplate(), new LordLeggings(), new LordBoots()
        );
    }

    // ── Zombie Soldier (EPIC) ───────────────────────────────────────────
    public static final class SoldierHelmet implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_SOLDIER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Soldier Helmet", ItemType.HELMET, SOLDIER_COLOR, 21, 43, 0, 0, 0, SOLDIER_DESC);
        }
    }
    public static final class SoldierChestplate implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_SOLDIER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Soldier Chestplate", ItemType.CHESTPLATE, SOLDIER_COLOR, 43, 81, 0, 0, 0, SOLDIER_DESC);
        }
    }
    public static final class SoldierLeggings implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_SOLDIER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Soldier Leggings", ItemType.LEGGINGS, SOLDIER_COLOR, 34, 71, 0, 0, 0, SOLDIER_DESC);
        }
    }
    public static final class SoldierBoots implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_SOLDIER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Soldier Boots", ItemType.BOOTS, SOLDIER_COLOR, 17, 36, 0, 0, 0, SOLDIER_DESC);
        }
    }

    // ── Zombie Knight (EPIC) ────────────────────────────────────────────
    public static final class KnightHelmet implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_KNIGHT_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Knight Helmet", ItemType.HELMET, null, 0, 54, 10, 0, 5, KNIGHT_DESC);
        }
    }
    public static final class KnightChestplate implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_KNIGHT_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Knight Chestplate", ItemType.CHESTPLATE, null, 0, 96, 20, 0, 5, KNIGHT_DESC);
        }
    }
    public static final class KnightLeggings implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_KNIGHT_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Knight Leggings", ItemType.LEGGINGS, null, 0, 85, 15, 0, 5, KNIGHT_DESC);
        }
    }
    public static final class KnightBoots implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_KNIGHT_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Knight Boots", ItemType.BOOTS, null, 0, 46, 10, 0, 5, KNIGHT_DESC);
        }
    }

    // ── Zombie Commander (EPIC) ─────────────────────────────────────────
    public static final class CommanderHelmet implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_COMMANDER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Commander Helmet", ItemType.HELMET, COMMANDER_COLOR, 39, 22, 8, 4, 0, COMMANDER_DESC);
        }
    }
    public static final class CommanderChestplate implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_COMMANDER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Commander Chestplate", ItemType.CHESTPLATE, COMMANDER_COLOR, 59, 35, 8, 4, 0, COMMANDER_DESC);
        }
    }
    public static final class CommanderLeggings implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_COMMANDER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Commander Leggings", ItemType.LEGGINGS, COMMANDER_COLOR, 51, 30, 8, 4, 0, COMMANDER_DESC);
        }
    }
    public static final class CommanderBoots implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_COMMANDER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Commander Boots", ItemType.BOOTS, COMMANDER_COLOR, 32, 17, 8, 4, 0, COMMANDER_DESC);
        }
    }

    // ── Zombie Lord (EPIC) ──────────────────────────────────────────────
    public static final class LordHelmet implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_LORD_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Lord Helmet", ItemType.HELMET, LORD_COLOR, 56, 25, 7, 7, 0, LORD_DESC);
        }
    }
    public static final class LordChestplate implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_LORD_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Lord Chestplate", ItemType.CHESTPLATE, LORD_COLOR, 85, 39, 7, 7, 0, LORD_DESC);
        }
    }
    public static final class LordLeggings implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_LORD_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Lord Leggings", ItemType.LEGGINGS, LORD_COLOR, 73, 33, 7, 7, 0, LORD_DESC);
        }
    }
    public static final class LordBoots implements ItemDefinition {
        @Override public String getItemId() { return "ZOMBIE_LORD_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder b) {
            return piece(b, "Zombie Lord Boots", ItemType.BOOTS, LORD_COLOR, 45, 19, 7, 7, 0, LORD_DESC);
        }
    }
}
