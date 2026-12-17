package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.gemstone.GemstoneSlot;
import fun.ascent.skyblock.item.gemstone.GemstoneSlotType;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.combat.CombatCalculator;
import fun.ascent.skyblock.player.stats.Stats;
import fun.ascent.skyblock.util.ItemTeleport;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.timer.TaskSchedule;

import java.util.List;

/**
 * The refined Necron's Blade variants (Valkyrie, Astraea, Scylla) plus the
 * unrefined Necron's Blade.
 *
 * <p>All three refined blades share the Wither Impact ability (the three
 * Wither Scrolls combined: teleport 10 blocks, 10,000 ability damage in a
 * 6 block radius, Wither Shield) using the same flow as the existing
 * Hyperion definition. Their base stats and per-Catacombs-level passives
 * differ and come from the Hypixel item API / wiki:</p>
 * <ul>
 *   <li>Valkyrie: +270 Damage, +145 Strength, +60 Ferocity, +60 Intelligence;
 *       +1 Damage and +1 Strength per Catacombs level.</li>
 *   <li>Astraea: +270 Damage, +150 Strength, +250 Defense, +20 True Defense,
 *       +30 Ferocity, +50 Intelligence; +1 Damage and +2 Defense per level.</li>
 *   <li>Scylla: +270 Damage, +150 Strength, +12% Crit Chance, +35% Crit Damage,
 *       +30 Ferocity, +50 Intelligence; +1 Damage and +1 Crit Damage per level.</li>
 * </ul>
 */
public final class WitherBlades {

    private WitherBlades() {}

    private static final ItemAbility WITHER_IMPACT = new ItemAbility(
            "Wither Impact", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Teleport <green>10 blocks</green> ahead of you. Then implode dealing",
                    "<red>10,000 <gray>damage to nearby enemies. Also applies the Wither",
                    "Shield scroll ability reducing mob damage taken and granting",
                    "an absorption shield for <green>5 <gray>seconds."),
            300, 0, 0, 0
    );

    public static List<ItemDefinition> all() {
        return List.of(
                new Valkyrie(),
                new Astraea(),
                new Scylla(),
                new NecronBladeUnrefined()
        );
    }

    /** Wither Impact: explosion + teleport + Wither Shield sounds, same flow as Hyperion. */
    private static void castWitherImpact(SkyblockPlayer player) {
        player.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 1.2f, 1.0f));
        ItemTeleport.teleport(player, 10, false, false);
        if (player.getInstance() == null) return;

        MinecraftServer.getSchedulerManager().buildTask(() -> {
            if (!player.isOnline()) return;
            player.playSound(Sound.sound(Key.key("entity.zombie_villager.cured"), Sound.Source.PLAYER, 1.0f, 1.2f));
        }).delay(TaskSchedule.tick(2)).schedule();

        for (Entity entity : player.getInstance().getNearbyEntities(player.getPosition(), 6)) {
            if (entity instanceof SkyblockMobEntity mob && !mob.isRemoved()) {
                float abilityHit = (float) CombatCalculator.abilityDamage(player, 10000.0);
                mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), abilityHit));
            }
        }
    }

    // ── Valkyrie ────────────────────────────────────────────────────────
    public static final class Valkyrie implements ItemDefinition {
        public static final String ID = "VALKYRIE";

        @Override public String getItemId() { return ID; }
        @Override public ItemAbility ability() { return WITHER_IMPACT; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            builder.displayName("Valkyrie");
            builder.itemType(ItemType.SWORD);
            builder.dungeon(true);
            // Gemstone slots come from the API cache in ItemRegistry.convert(); do not add duplicates here.
            builder.description(
                    "Deals +<red>50% <gray>damage to Withers. Grants <red>+1 Damage",
                    "and <red>+1 Strength <gray>per <red>Catacombs <gray>level.");
            return builder
                    .stat(Stats.DAMAGE, 270)
                    .stat(Stats.STRENGTH, 145)
                    .stat(Stats.FEROCITY, 60)
                    .stat(Stats.INTELLIGENCE, 60)
                    .ability(WITHER_IMPACT);
        }

        @Override public void onRightClick(SkyblockPlayer player) { castWitherImpact(player); }
    }

    // ── Astraea ─────────────────────────────────────────────────────────
    public static final class Astraea implements ItemDefinition {
        public static final String ID = "ASTRAEA";

        @Override public String getItemId() { return ID; }
        @Override public ItemAbility ability() { return WITHER_IMPACT; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            builder.displayName("Astraea");
            builder.itemType(ItemType.SWORD);
            builder.dungeon(true);
            // Gemstone slots come from the API cache in ItemRegistry.convert(); do not add duplicates here.
            builder.description(
                    "Deals +<red>50% <gray>damage to Withers. Grants <red>+1 Damage",
                    "and <green>+2 Defense <gray>per <red>Catacombs <gray>level.");
            return builder
                    .stat(Stats.DEFENSE, 250)
                    .stat(Stats.DAMAGE, 270)
                    .stat(Stats.STRENGTH, 150)
                    .stat(Stats.FEROCITY, 30)
                    .stat(Stats.TRUE_DEFENSE, 20)
                    .stat(Stats.INTELLIGENCE, 50)
                    .ability(WITHER_IMPACT);
        }

        @Override public void onRightClick(SkyblockPlayer player) { castWitherImpact(player); }
    }

    // ── Scylla ──────────────────────────────────────────────────────────
    public static final class Scylla implements ItemDefinition {
        public static final String ID = "SCYLLA";

        @Override public String getItemId() { return ID; }
        @Override public ItemAbility ability() { return WITHER_IMPACT; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            builder.displayName("Scylla");
            builder.itemType(ItemType.SWORD);
            builder.dungeon(true);
            // Gemstone slots come from the API cache in ItemRegistry.convert(); do not add duplicates here.
            builder.description(
                    "Deals +<red>50% <gray>damage to Withers. Grants <red>+1 Damage",
                    "and <blue>+1 Crit Damage <gray>per <red>Catacombs <gray>level.");
            return builder
                    .stat(Stats.DAMAGE, 270)
                    .stat(Stats.STRENGTH, 150)
                    .stat(Stats.CRITICAL_DAMAGE, 35)
                    .stat(Stats.CRITICAL_CHANCE, 12)
                    .stat(Stats.FEROCITY, 30)
                    .stat(Stats.INTELLIGENCE, 50)
                    .ability(WITHER_IMPACT);
        }

        @Override public void onRightClick(SkyblockPlayer player) { castWitherImpact(player); }
    }

    // ── Necron's Blade (Unrefined) ──────────────────────────────────────
    public static final class NecronBladeUnrefined implements ItemDefinition {
        public static final String ID = "NECRON_BLADE";

        @Override public String getItemId() { return ID; }

        @Override
        public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
            builder.displayName("Necron's Blade (Unrefined)");
            builder.itemType(ItemType.SWORD);
            builder.dungeon(true);
            builder.description(
                    "Deals +<red>50% <gray>damage to Withers.",
                    "Right-click to use your class ability!");
            return builder
                    .stat(Stats.DAMAGE, 260)
                    .stat(Stats.STRENGTH, 110)
                    .stat(Stats.FEROCITY, 30)
                    .stat(Stats.INTELLIGENCE, 50);
        }
    }
}
