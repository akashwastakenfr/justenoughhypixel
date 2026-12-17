package fun.ascent.skyblock.pets;

import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.skill.SkillType;
import fun.ascent.skyblock.player.stats.StatCategory;
import fun.ascent.skyblock.player.stats.Stats;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Computes the total stat bonuses granted by one pet at its current rarity and level.
 *
 * <p>Direct per-level stats come from {@link PetType#baseStats}. Conditional perks are
 * layered on top using {@code rawWithoutPet} (the player's stats with all pet effects
 * excluded) so multiplicative perks such as Ender Dragon's Superior, Tiger's Merciless
 * Swipe, Golden Dragon's Dragon's Greed / Legendary Treasure and Elephant's Walking
 * Fortress match their Hypixel formulas without feedback loops.</p>
 */
public final class PetBonuses {

    private PetBonuses() {
    }

    public static Map<Stats, Double> compute(SkyblockPlayer player, OwnedPet pet,
                                             ToDoubleFunction<Stats> rawWithoutPet) {
        Map<Stats, Double> bonus = new EnumMap<>(Stats.class);
        if (pet == null || pet.getType() == null || pet.getRarity() == null) return bonus;

        PetType type = pet.getType();
        Rarity rarity = pet.getRarity();
        int level = pet.getLevel();
        if (!type.isHatched(level)) return bonus;

        if (rawWithoutPet == null) rawWithoutPet = stat -> 0.0;

        // 1) Direct per-level stats.
        type.baseStats(rarity, level).forEach((stat, value) -> add(bonus, stat, value));

        switch (type) {
            case ENDER_DRAGON -> applyEnderDragon(player, type, rarity, level, bonus, rawWithoutPet);
            case GOLDEN_DRAGON -> applyGoldenDragon(player, type, level, bonus, rawWithoutPet);
            case BABY_YETI -> applyBabyYeti(player, type, rarity, level, bonus, rawWithoutPet);
            case WOLF -> applyWolf(player, type, rarity, level, bonus);
            case TIGER -> applyTiger(type, rarity, level, bonus, rawWithoutPet);
            case ELEPHANT -> applyElephant(type, rarity, level, bonus, rawWithoutPet);
        }

        bonus.entrySet().removeIf(e -> e.getValue() == null || Math.abs(e.getValue()) < 1e-9);
        return bonus;
    }

    private static void applyEnderDragon(SkyblockPlayer player, PetType type, Rarity rarity, int level,
                                         Map<Stats, Double> bonus, ToDoubleFunction<Stats> rawWithoutPet) {
        // Superior: +0.1% of all Combat stats per level (Legendary), calculated on total stats incl. this pet's base stats.
        double pct = type.superiorPercentPerLevel(rarity) * level / 100.0;
        if (pct > 0) {
            for (Stats stat : Stats.values()) {
                if (stat.getStatCategory() != StatCategory.COMBAT) continue;
                double total = Math.max(0.0, rawWithoutPet.applyAsDouble(stat)) + bonus.getOrDefault(stat, 0.0);
                if (total > 0) add(bonus, stat, total * pct);
            }
        }
        // One with the Dragons: while holding an Aspect of the Dragons, +0.5 Damage and +0.3 Strength per level.
        if (PetConditions.holdingAotd(player)) {
            add(bonus, Stats.DAMAGE, type.aotdDamagePerLevel() * level);
            add(bonus, Stats.STRENGTH, type.aotdStrengthPerLevel() * level);
        }
    }

    private static void applyGoldenDragon(SkyblockPlayer player, PetType type, int level,
                                           Map<Stats, Double> bonus, ToDoubleFunction<Stats> rawWithoutPet) {
        // Shining Scales: +15 Strength for each digit in the Gold Collection (capped at 100M = 9 digits).
        add(bonus, Stats.STRENGTH, type.shiningScalesStrengthPerDigit() * PetConditions.goldDigits(player));

        // Dragon's Greed: +0.0025% Strength per 5 Magic Find per level (max 50 Magic Find counted).
        double magicFind = Math.max(0.0, rawWithoutPet.applyAsDouble(Stats.MAGIC_FIND));
        double greedPct = Math.min(magicFind, 50.0) / 5.0 * type.dragonsGreedPer5MfPercent(level) / 100.0;
        if (greedPct > 0) {
            double strengthPool = Math.max(0.0, rawWithoutPet.applyAsDouble(Stats.STRENGTH))
                    + bonus.getOrDefault(Stats.STRENGTH, 0.0);
            if (strengthPool > 0) add(bonus, Stats.STRENGTH, strengthPool * greedPct);
        }

        // Legendary Treasure: +0.00125% Damage per level for every million coins in the bank (cap 1B coins).
        double bank = PetConditions.bankCoins(player);
        double treasurePct = Math.min(bank, PetConditions.BANK_CAP) / 1_000_000.0
                * type.legendaryTreasurePerMillionPercent(level) / 100.0;
        if (treasurePct > 0) {
            double rawDamage = Math.max(0.0, rawWithoutPet.applyAsDouble(Stats.DAMAGE));
            if (rawDamage > 0) add(bonus, Stats.DAMAGE, rawDamage * treasurePct);
        }
    }

    private static void applyBabyYeti(SkyblockPlayer player, PetType type, Rarity rarity, int level,
                                      Map<Stats, Double> bonus, ToDoubleFunction<Stats> rawWithoutPet) {
        if (!PetConditions.inJerrysWorkshop(player)) return;
        double coldPct = type.coldBreezePerLevel(rarity) * level / 100.0;
        if (coldPct > 0) {
            for (Stats stat : Stats.values()) {
                StatCategory category = stat.getStatCategory();
                if (category != StatCategory.COMBAT && category != StatCategory.FISHING) continue;
                double total = Math.max(0.0, rawWithoutPet.applyAsDouble(stat)) + bonus.getOrDefault(stat, 0.0);
                if (total > 0) add(bonus, stat, total * coldPct);
            }
        }
        double tracking = type.familyGatheringTrackingPerLevel(rarity) * level;
        if (tracking > 0) add(bonus, Stats.TRACKING, tracking);
    }

    private static void applyWolf(SkyblockPlayer player, PetType type, Rarity rarity, int level,
                                  Map<Stats, Double> bonus) {
        double perWolf = type.packLeaderPerLevel(rarity) * level;
        if (perWolf > 0) {
            int wolves = PetConditions.nearbyWolves(player, PetConditions.PACK_RADIUS);
            if (wolves > 0) add(bonus, Stats.CRITICAL_DAMAGE, perWolf * wolves);
        }
        add(bonus, Stats.COMBAT_WISDOM, type.combatWisdomPerLevel(rarity) * level);
    }

    private static void applyTiger(PetType type, Rarity rarity, int level,
                                   Map<Stats, Double> bonus, ToDoubleFunction<Stats> rawWithoutPet) {
        // Merciless Swipe is multiplicative: it boosts total Ferocity (other sources + the Tiger's own base Ferocity).
        double swipePct = type.mercilessSwipePerLevel(rarity) * level / 100.0;
        if (swipePct <= 0) return;
        double baseFerocity = bonus.getOrDefault(Stats.FEROCITY, 0.0);
        double totalFerocity = Math.max(0.0, rawWithoutPet.applyAsDouble(Stats.FEROCITY)) + baseFerocity;
        if (totalFerocity > 0) add(bonus, Stats.FEROCITY, totalFerocity * swipePct);
    }

    private static void applyElephant(PetType type, Rarity rarity, int level,
                                      Map<Stats, Double> bonus, ToDoubleFunction<Stats> rawWithoutPet) {
        // Stomp: +X Defense for every 100 Speed.
        double stompPer100 = type.stompPerLevel(rarity) * level;
        double speed = Math.max(0.0, rawWithoutPet.applyAsDouble(Stats.SPEED));
        double stompDefense = stompPer100 * Math.floor(speed / 100.0 + 1e-9);
        if (stompDefense > 0) add(bonus, Stats.DEFENSE, stompDefense);

        // Walking Fortress: +0.01 Health per level for every 10 Defense (Rare+).
        double fortressPer10 = type.walkingFortressPerLevel(rarity) * level;
        if (fortressPer10 > 0) {
            double totalDefense = Math.max(0.0, rawWithoutPet.applyAsDouble(Stats.DEFENSE))
                    + bonus.getOrDefault(Stats.DEFENSE, 0.0);
            double defenseHealth = fortressPer10 * Math.floor(totalDefense / 10.0 + 1e-9);
            if (defenseHealth > 0) add(bonus, Stats.HEALTH, defenseHealth);
        }

        // Trunk Efficiency: +1.5 Farming Fortune per level (Legendary+).
        add(bonus, Stats.FARMING_FORTUNE, type.trunkEfficiencyPerLevel(rarity) * level);
    }

    /** Adds (and merges) a stat bonus, quantized to 4 decimals so periodic refreshes compare cleanly. */
    private static void add(Map<Stats, Double> bonus, Stats stat, double value) {
        if (stat == null || value == 0.0 || Double.isNaN(value) || Double.isInfinite(value)) return;
        double merged = bonus.getOrDefault(stat, 0.0) + value;
        double quantized = Math.round(merged * 10000.0) / 10000.0;
        if (quantized == 0.0) bonus.remove(stat);
        else bonus.put(stat, quantized);
    }

    /** True when the pet's attributed skill matches the skill that granted XP. */
    public static boolean matchesSkill(SkillType petSkill, SkillType gainedSkill) {
        return petSkill != null && petSkill == gainedSkill;
    }
}
