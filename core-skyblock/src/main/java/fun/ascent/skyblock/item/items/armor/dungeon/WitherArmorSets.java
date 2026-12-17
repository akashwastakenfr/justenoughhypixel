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
 * Catacombs Floor VII Wither armor sets: Wither, Necron's, Storm's, Goldor's
 * and Maxor's Armor (all LEGENDARY, 4 pieces each).
 *
 * <p>Note: the legacy {@code armor/NecronArmor.java} and {@code armor/WitherArmor.java}
 * definitions register the same item ids without stats. Register these classes
 * AFTER them in ItemCatalog so the full-stat definitions override the legacy ones.</p>
 */
public final class WitherArmorSets {

    private WitherArmorSets() {}

    private static final String[] WITHERBORN = {
            " ",
            "<gold>Full Set Bonus: Witherborn",
            "Spawns a wither minion every <yellow>30 <gray>seconds up to a maximum of <green>1 <gray>wither.",
            "Your withers will travel to and explode on nearby enemies."
    };

    private static final String WITHER_RESIST = "Reduces the damage you take from withers by <red>10%<gray>.";
    private static final String WITHER_RESIST_PIECE = "Reduces the damage you take from withers by <red>10% <gray>per piece.";
    private static final String MAXOR_BONUS = "Reduces the damage you take from withers by <red>10% <gray>and increases your arrow damage by <red>5% <gray>per piece.";

    private static SkyblockItem.Builder base(SkyblockItem.Builder builder, String name, ItemType type,
                                              int r, int g, int b, GemstoneSlotType[] slots, String effect) {
        builder.displayName(name);
        builder.itemType(type);
        builder.dungeon(true);
        // Gemstone slots are added from the API cache in ItemRegistry.convert(); adding them here duplicated them in lore.
        builder.armorColor(new Color(r, g, b));
        return builder.description(effect, WITHERBORN[0], WITHERBORN[1], WITHERBORN[2], WITHERBORN[3]);
    }

    public static List<ItemDefinition> all() {
        return List.of(
                new WitherHelmet(), new WitherChestplate(), new WitherLeggings(), new WitherBoots(),
                new NecronHelmet(), new NecronChestplate(), new NecronLeggings(), new NecronBoots(),
                new StormHelmet(), new StormChestplate(), new StormLeggings(), new StormBoots(),
                new GoldorHelmet(), new GoldorChestplate(), new GoldorLeggings(), new GoldorBoots(),
                new MaxorHelmet(), new MaxorChestplate(), new MaxorLeggings(), new MaxorBoots()
        );
    }

    private static final GemstoneSlotType[] NONE = {};
    private static final GemstoneSlotType[] JASPER_COMBAT = {GemstoneSlotType.JASPER, GemstoneSlotType.COMBAT};
    private static final GemstoneSlotType[] SAPPHIRE_COMBAT = {GemstoneSlotType.SAPPHIRE, GemstoneSlotType.COMBAT};
    private static final GemstoneSlotType[] DEFENSIVE_COMBAT = {GemstoneSlotType.DEFENSIVE, GemstoneSlotType.COMBAT};
    private static final GemstoneSlotType[] COMBAT_COMBAT = {GemstoneSlotType.COMBAT, GemstoneSlotType.COMBAT};

    // ── Wither Armor ────────────────────────────────────────────────────
    public static final class WitherHelmet implements ItemDefinition {
        @Override public String getItemId() { return "WITHER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Wither Helmet", ItemType.HELMET, 0, 0, 0, NONE, WITHER_RESIST);
            return builder.stat(Stats.DEFENSE, 100).stat(Stats.HEALTH, 200).stat(Stats.INTELLIGENCE, 30);
        }
    }
    public static final class WitherChestplate implements ItemDefinition {
        @Override public String getItemId() { return "WITHER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Wither Chestplate", ItemType.CHESTPLATE, 0, 0, 0, NONE, WITHER_RESIST);
            return builder.stat(Stats.DEFENSE, 250).stat(Stats.HEALTH, 300).stat(Stats.INTELLIGENCE, 10);
        }
    }
    public static final class WitherLeggings implements ItemDefinition {
        @Override public String getItemId() { return "WITHER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Wither Leggings", ItemType.LEGGINGS, 0, 0, 0, NONE, WITHER_RESIST);
            return builder.stat(Stats.DEFENSE, 220).stat(Stats.HEALTH, 250).stat(Stats.INTELLIGENCE, 10);
        }
    }
    public static final class WitherBoots implements ItemDefinition {
        @Override public String getItemId() { return "WITHER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Wither Boots", ItemType.BOOTS, 0, 0, 0, NONE, WITHER_RESIST);
            return builder.stat(Stats.DEFENSE, 150).stat(Stats.HEALTH, 180).stat(Stats.INTELLIGENCE, 10);
        }
    }

    // ── Necron's Armor ──────────────────────────────────────────────────
    public static final class NecronHelmet implements ItemDefinition {
        @Override public String getItemId() { return "POWER_WITHER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Necron's Helmet", ItemType.HELMET, 231, 65, 60, JASPER_COMBAT, WITHER_RESIST);
            return builder.stat(Stats.DEFENSE, 100).stat(Stats.HEALTH, 180).stat(Stats.STRENGTH, 40)
                    .stat(Stats.CRITICAL_DAMAGE, 30).stat(Stats.INTELLIGENCE, 30);
        }
    }
    public static final class NecronChestplate implements ItemDefinition {
        @Override public String getItemId() { return "POWER_WITHER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Necron's Chestplate", ItemType.CHESTPLATE, 231, 92, 60, JASPER_COMBAT, WITHER_RESIST);
            return builder.stat(Stats.DEFENSE, 140).stat(Stats.HEALTH, 260).stat(Stats.STRENGTH, 40)
                    .stat(Stats.CRITICAL_DAMAGE, 30).stat(Stats.INTELLIGENCE, 10);
        }
    }
    public static final class NecronLeggings implements ItemDefinition {
        @Override public String getItemId() { return "POWER_WITHER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Necron's Leggings", ItemType.LEGGINGS, 231, 110, 60, JASPER_COMBAT, WITHER_RESIST);
            return builder.stat(Stats.DEFENSE, 125).stat(Stats.HEALTH, 230).stat(Stats.STRENGTH, 40)
                    .stat(Stats.CRITICAL_DAMAGE, 30).stat(Stats.INTELLIGENCE, 10);
        }
    }
    public static final class NecronBoots implements ItemDefinition {
        @Override public String getItemId() { return "POWER_WITHER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Necron's Boots", ItemType.BOOTS, 231, 110, 60, JASPER_COMBAT, WITHER_RESIST);
            return builder.stat(Stats.DEFENSE, 85).stat(Stats.HEALTH, 145).stat(Stats.STRENGTH, 40)
                    .stat(Stats.CRITICAL_DAMAGE, 30).stat(Stats.INTELLIGENCE, 10);
        }
    }

    // ── Storm's Armor ───────────────────────────────────────────────────
    public static final class StormHelmet implements ItemDefinition {
        @Override public String getItemId() { return "WISE_WITHER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Storm's Helmet", ItemType.HELMET, 23, 147, 196, SAPPHIRE_COMBAT, WITHER_RESIST_PIECE);
            return builder.stat(Stats.DEFENSE, 80).stat(Stats.HEALTH, 180).stat(Stats.INTELLIGENCE, 400);
        }
    }
    public static final class StormChestplate implements ItemDefinition {
        @Override public String getItemId() { return "WISE_WITHER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Storm's Chestplate", ItemType.CHESTPLATE, 23, 168, 196, SAPPHIRE_COMBAT, WITHER_RESIST_PIECE);
            return builder.stat(Stats.DEFENSE, 120).stat(Stats.HEALTH, 260).stat(Stats.INTELLIGENCE, 250);
        }
    }
    public static final class StormLeggings implements ItemDefinition {
        @Override public String getItemId() { return "WISE_WITHER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Storm's Leggings", ItemType.LEGGINGS, 28, 212, 228, SAPPHIRE_COMBAT, WITHER_RESIST_PIECE);
            return builder.stat(Stats.DEFENSE, 105).stat(Stats.HEALTH, 230).stat(Stats.INTELLIGENCE, 250);
        }
    }
    public static final class StormBoots implements ItemDefinition {
        @Override public String getItemId() { return "WISE_WITHER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Storm's Boots", ItemType.BOOTS, 28, 212, 228, SAPPHIRE_COMBAT, WITHER_RESIST_PIECE);
            return builder.stat(Stats.DEFENSE, 65).stat(Stats.HEALTH, 145).stat(Stats.INTELLIGENCE, 250);
        }
    }

    // ── Goldor's Armor ──────────────────────────────────────────────────
    public static final class GoldorHelmet implements ItemDefinition {
        @Override public String getItemId() { return "TANK_WITHER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Goldor's Helmet", ItemType.HELMET, 69, 65, 60, DEFENSIVE_COMBAT, WITHER_RESIST_PIECE);
            return builder.stat(Stats.DEFENSE, 180).stat(Stats.HEALTH, 210).stat(Stats.INTELLIGENCE, 30);
        }
    }
    public static final class GoldorChestplate implements ItemDefinition {
        @Override public String getItemId() { return "TANK_WITHER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Goldor's Chestplate", ItemType.CHESTPLATE, 101, 96, 90, DEFENSIVE_COMBAT, WITHER_RESIST_PIECE);
            return builder.stat(Stats.DEFENSE, 275).stat(Stats.HEALTH, 310).stat(Stats.INTELLIGENCE, 20);
        }
    }
    public static final class GoldorLeggings implements ItemDefinition {
        @Override public String getItemId() { return "TANK_WITHER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Goldor's Leggings", ItemType.LEGGINGS, 136, 131, 126, DEFENSIVE_COMBAT, WITHER_RESIST_PIECE);
            return builder.stat(Stats.DEFENSE, 240).stat(Stats.HEALTH, 260).stat(Stats.INTELLIGENCE, 20);
        }
    }
    public static final class GoldorBoots implements ItemDefinition {
        @Override public String getItemId() { return "TANK_WITHER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Goldor's Boots", ItemType.BOOTS, 136, 131, 126, DEFENSIVE_COMBAT, WITHER_RESIST_PIECE);
            return builder.stat(Stats.DEFENSE, 165).stat(Stats.HEALTH, 190).stat(Stats.INTELLIGENCE, 20);
        }
    }

    // ── Maxor's Armor ───────────────────────────────────────────────────
    public static final class MaxorHelmet implements ItemDefinition {
        @Override public String getItemId() { return "SPEED_WITHER_HELMET"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Maxor's Helmet", ItemType.HELMET, 74, 20, 183, COMBAT_COMBAT, MAXOR_BONUS);
            return builder.stat(Stats.SPEED, 30).stat(Stats.DEFENSE, 80).stat(Stats.HEALTH, 180)
                    .stat(Stats.CRITICAL_DAMAGE, 45).stat(Stats.INTELLIGENCE, 15);
        }
    }
    public static final class MaxorChestplate implements ItemDefinition {
        @Override public String getItemId() { return "SPEED_WITHER_CHESTPLATE"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Maxor's Chestplate", ItemType.CHESTPLATE, 93, 47, 185, COMBAT_COMBAT, MAXOR_BONUS);
            return builder.stat(Stats.SPEED, 30).stat(Stats.DEFENSE, 120).stat(Stats.HEALTH, 260)
                    .stat(Stats.CRITICAL_DAMAGE, 45).stat(Stats.INTELLIGENCE, 10);
        }
    }
    public static final class MaxorLeggings implements ItemDefinition {
        @Override public String getItemId() { return "SPEED_WITHER_LEGGINGS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Maxor's Leggings", ItemType.LEGGINGS, 137, 105, 200, COMBAT_COMBAT, MAXOR_BONUS);
            return builder.stat(Stats.SPEED, 30).stat(Stats.DEFENSE, 105).stat(Stats.HEALTH, 230)
                    .stat(Stats.CRITICAL_DAMAGE, 45).stat(Stats.INTELLIGENCE, 10);
        }
    }
    public static final class MaxorBoots implements ItemDefinition {
        @Override public String getItemId() { return "SPEED_WITHER_BOOTS"; }
        @Override public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Maxor's Boots", ItemType.BOOTS, 137, 105, 200, COMBAT_COMBAT, MAXOR_BONUS);
            return builder.stat(Stats.SPEED, 30).stat(Stats.DEFENSE, 65).stat(Stats.HEALTH, 145)
                    .stat(Stats.CRITICAL_DAMAGE, 45).stat(Stats.INTELLIGENCE, 10);
        }
    }
}
