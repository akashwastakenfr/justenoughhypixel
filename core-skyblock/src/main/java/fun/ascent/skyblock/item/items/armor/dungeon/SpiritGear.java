package fun.ascent.skyblock.item.items.armor.dungeon;

import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.color.Color;

import java.util.List;
import java.util.Map;

/**
 * Spirit Boots ({@code THORNS_BOOTS}, Catacombs Floor IV) and Spirit Mask
 * ({@code SPIRIT_MASK}, Master Mode Floor IV).
 */
public final class SpiritGear {

    private SpiritGear() {}

    public static List<ItemDefinition> all() {
        return List.of(new SpiritBoots(), new SpiritMask());
    }

    public static final class SpiritBoots implements ItemDefinition {

        public static final String ID = "THORNS_BOOTS";

        private static final ItemAbility ABILITY = new ItemAbility(
                "Spirit Glide", ItemAbility.AbilityType.SNEAK,
                List.of("Press and hold Sneak to fly around as a spirit."),
                250, 0, 0, 60
        );

        @Override public String getItemId() { return ID; }

        @Override public ItemAbility ability() { return ABILITY; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            builder.displayName("Spirit Boots");
            builder.itemType(ItemType.BOOTS);
            builder.dungeon(true);
            builder.armorColor(new Color(191, 191, 191));
            return builder
                    .stat(Stats.HEALTH, 150)
                    .stat(Stats.DEFENSE, 50)
                    .stat(Stats.STRENGTH, 25)
                    .stat(Stats.INTELLIGENCE, 50)
                    .stat(Stats.SPEED, 25)
                    .ability(ABILITY);
        }

        @Override
        public void onRightClick(SkyblockPlayer player) {
            player.applyEffect("spirit_glide", Map.of(Stats.SPEED, 100.0), 5);
            player.playSound(Sound.sound(Key.key("entity.ghast.hurt"), Sound.Source.PLAYER, 0.6f, 1.8f));
            player.sendActionBar(fun.ascent.common.StringUtility.text("<aqua>Spirit Glide <gray>activated!"));
        }
    }

    public static final class SpiritMask implements ItemDefinition {

        public static final String ID = "SPIRIT_MASK";

        @Override public String getItemId() { return ID; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            builder.displayName("Spirit Mask");
            builder.itemType(ItemType.HELMET);
            builder.dungeon(true);
            builder.description(
                    "<gold>Ability: Second Wind",
                    "Instead of dying, gain <white>+50 Speed <gray>and",
                    "damage immunity for <green>3 <gray>seconds.",
                    "<dark_gray>Cooldown: <green>30s");
            return builder
                    .stat(Stats.HEALTH, 100)
                    .stat(Stats.DEFENSE, 50)
                    .stat(Stats.INTELLIGENCE, 20)
                    .stat(Stats.SPEED, 15);
        }
    }
}
