package fun.ascent.skyblock.brewing;

import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.skill.SkillType;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.potion.Potion;
import net.minestom.server.potion.PotionEffect;

import java.util.Map;

/**
 * Applies brewed potion effects through the same SkyblockPlayer.applyEffect
 * pipeline used by God Potion / Dungeon Potion, plus vanilla mob effects.
 */
public final class BrewingEffects {

    public static final String EFFECT_PREFIX = "brewing_";

    /** Kinds already granted by an active God Potion: drinking a normal potion is blocked to avoid double-stacking. */
    private static final java.util.Set<PotionKind> GOD_POTION_COVERED = java.util.EnumSet.of(
            PotionKind.SPEED, PotionKind.STRENGTH, PotionKind.CRITICAL, PotionKind.ARCHERY,
            PotionKind.REGENERATION, PotionKind.MANA, PotionKind.RESISTANCE,
            PotionKind.NIGHT_VISION, PotionKind.WATER_BREATHING
    );

    private BrewingEffects() {}

    public static String effectId(PotionKind kind) {
        return EFFECT_PREFIX + kind.getId();
    }

    public static boolean isCoveredByGodPotion(PotionKind kind) {
        return kind != null && GOD_POTION_COVERED.contains(kind);
    }

    /** Alchemy skill extends potion duration by +1% per level (max +60%). */
    public static int effectiveDurationSeconds(SkyblockPlayer player, PotionState state) {
        int base = state.durationSeconds();
        if (base <= 0) return 0;
        int alchemyLevel = 0;
        try {
            if (player != null && player.getSkillData() != null) {
                alchemyLevel = Math.max(0, Math.min(60, player.getSkillData().getLevel(SkillType.ALCHEMY)));
            }
        } catch (Throwable ignored) {
        }
        return (int) Math.max(1L, Math.round(base * (1.0 + 0.01 * alchemyLevel)));
    }

    /**
     * Applies stats + vanilla effects. Instant potions heal/restore mana directly.
     * Safe to call for WATER/AWKWARD (no-op).
     */
    public static void apply(SkyblockPlayer player, PotionState state) {
        if (player == null || state == null || !state.kind().isEffect()) return;
        PotionKind kind = state.kind();
        int level = state.level();
        int duration = effectiveDurationSeconds(player, state);

        try {
            Map<Stats, Double> bonuses = kind.statBonuses(level);
            if (!bonuses.isEmpty() && duration > 0) {
                player.applyEffect(effectId(kind), bonuses, duration);
            }
        } catch (Throwable ignored) {
        }

        try {
            if (kind == PotionKind.HEALING) {
                if (player.getActiveProfileData() != null) {
                    player.addHealth(20.0 * level);
                }
            } else if (kind == PotionKind.MANA) {
                if (player.getActiveProfileData() != null) {
                    player.addMana(50.0 * level);
                }
            }
        } catch (Throwable ignored) {
        }

        for (PotionKind.VanillaEffect spec : kind.vanillaEffects(level, duration)) {
            applyVanilla(player, spec);
        }

        try {
            player.updatePlayer();
        } catch (Throwable ignored) {
        }
    }

    private static void applyVanilla(SkyblockPlayer player, PotionKind.VanillaEffect spec) {
        try {
            PotionEffect effect = PotionEffect.fromKey("minecraft:" + spec.key());
            if (effect == null) effect = PotionEffect.fromKey(spec.key());
            if (effect == null) return;
            int ticks = Math.max(1, spec.durationTicks());
            player.addEffect(new Potion(effect, Math.max(0, spec.amplifier()), ticks));
        } catch (Throwable ignored) {
        }
    }
}
