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
 * Shadow Assassin Armor (Catacombs Floor V, EPIC).
 *
 * <p>Stats from the Hypixel item API: each piece grants Health, Defense,
 * Strength, Crit Damage and Speed, plus one Jasper gemstone slot.</p>
 */
public final class ShadowAssassinArmor {

    private ShadowAssassinArmor() {}

    private static final Color COLOR = new Color(0, 0, 0);

    private static final String[] FULL_SET = {
            " ",
            "<gold>Full Set Bonus: Shadow Assassin",
            "Grants <red>+1 Strength <gray>for every mob you kill in <red>The Catacombs.",
            "<dark_gray>(Strength resets after each run)"
    };

    private static SkyblockItem.Builder base(SkyblockItem.Builder builder, String name, ItemType type,
                                              double health, double defense, double strength,
                                              double critDamage, double speed) {
        builder.displayName(name);
        builder.itemType(type);
        builder.dungeon(true);
        builder.armorColor(COLOR);
        return builder
                .stat(Stats.HEALTH, health)
                .stat(Stats.DEFENSE, defense)
                .stat(Stats.STRENGTH, strength)
                .stat(Stats.CRITICAL_DAMAGE, critDamage)
                .stat(Stats.SPEED, speed);
    }

    public static List<ItemDefinition> all() {
        return List.of(
                new ShadowAssassinHelmet(),
                new ShadowAssassinChestplate(),
                new ShadowAssassinLeggings(),
                new ShadowAssassinBoots()
        );
    }

    public static final class ShadowAssassinHelmet implements ItemDefinition {
        public static final String ID = "SHADOW_ASSASSIN_HELMET";

        @Override public String getItemId() { return ID; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Shadow Assassin Helmet", ItemType.HELMET, 160, 70, 25, 25, 7);
            return builder.description(
                    "<gold>Piece Bonus: Pursuit",
                    "On teleport, gain invisibility and <aqua>+20 Speed <gray>for <green>10 <gray>seconds.",
                    "<dark_gray>Cooldown: <green>3s",
                    FULL_SET[0], FULL_SET[1], FULL_SET[2], FULL_SET[3]);
        }
    }

    public static final class ShadowAssassinChestplate implements ItemDefinition {
        public static final String ID = "SHADOW_ASSASSIN_CHESTPLATE";

        @Override public String getItemId() { return ID; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Shadow Assassin Chestplate", ItemType.CHESTPLATE, 240, 110, 25, 25, 7);
            return builder.description(
                    "<gold>Piece Bonus: Sinew",
                    "On teleport, gain <red>+10 Strength <gray>for <green>10 <gray>seconds.",
                    "<dark_gray>Cooldown: <green>3s",
                    FULL_SET[0], FULL_SET[1], FULL_SET[2], FULL_SET[3]);
        }
    }

    public static final class ShadowAssassinLeggings implements ItemDefinition {
        public static final String ID = "SHADOW_ASSASSIN_LEGGINGS";

        @Override public String getItemId() { return ID; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Shadow Assassin Leggings", ItemType.LEGGINGS, 210, 95, 25, 25, 7);
            return builder.description(
                    "<gold>Piece Bonus: Salubrious",
                    "On teleport, heal <red>+15 Health<gray>.",
                    "<dark_gray>Cooldown: <green>3s",
                    FULL_SET[0], FULL_SET[1], FULL_SET[2], FULL_SET[3]);
        }
    }

    public static final class ShadowAssassinBoots implements ItemDefinition {
        public static final String ID = "SHADOW_ASSASSIN_BOOTS";

        @Override public String getItemId() { return ID; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            base(builder, "Shadow Assassin Boots", ItemType.BOOTS, 125, 55, 25, 25, 7);
            return builder.description(
                    "<gold>Piece Bonus: Fluxation",
                    "On teleport, regen <aqua>+10 Mana<gray>.",
                    "<dark_gray>Cooldown: <green>3s",
                    FULL_SET[0], FULL_SET[1], FULL_SET[2], FULL_SET[3]);
        }
    }
}
