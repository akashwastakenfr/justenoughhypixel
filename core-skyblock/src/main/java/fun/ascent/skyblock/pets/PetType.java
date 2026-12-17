package fun.ascent.skyblock.pets;

import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.skill.SkillType;
import fun.ascent.skyblock.player.stats.Stats;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The six implemented Hypixel SkyBlock pets. Rarity, base stats, per-level growth,
 * ability wording and formulas follow the community wiki (hypixelskyblock.minecraft.wiki,
 * Dec 2026); skull textures come from Hypixel's item data.
 */
public enum PetType {

    ENDER_DRAGON("Ender Dragon",
            "aec3ff563290b13ff3bcc36898af7eaa988b6cc18dc254147f58374afe9b21b9",
            SkillType.COMBAT, 100,
            EnumSet.of(Rarity.EPIC, Rarity.LEGENDARY), Rarity.LEGENDARY),

    GOLDEN_DRAGON("Golden Dragon",
            "2e9f9b1fc014166cb46a093e5349b2bf6edd201b680d62e48dbf3af9b0459116",
            SkillType.COMBAT, 200,
            EnumSet.of(Rarity.LEGENDARY), Rarity.LEGENDARY),

    BABY_YETI("Baby Yeti",
            "ab126814fc3fa846dad934c349628a7a1de5b415021a03ef4211d62514d5",
            SkillType.FISHING, 100,
            EnumSet.range(Rarity.COMMON, Rarity.MYTHIC), Rarity.LEGENDARY),

    WOLF("Wolf",
            "dc3dd984bb659849bd52994046964c22725f717e986b12d548fd169367d494",
            SkillType.COMBAT, 100,
            EnumSet.range(Rarity.COMMON, Rarity.LEGENDARY), Rarity.LEGENDARY),

    TIGER("Tiger",
            "fc42638744922b5fcf62cd9bf27eeab91b2e72d6c70e86cc5aa3883993e9d84",
            SkillType.COMBAT, 100,
            EnumSet.range(Rarity.COMMON, Rarity.LEGENDARY), Rarity.LEGENDARY),

    ELEPHANT("Elephant",
            "7071a76f669db5ed6d32b48bb2dba55d5317d7f45225cb3267ec435cfa514",
            SkillType.FARMING, 100,
            EnumSet.range(Rarity.COMMON, Rarity.MYTHIC), Rarity.LEGENDARY);

    /** Level at which a Golden Dragon Egg hatches into the Golden Dragon pet. */
    public static final int GOLDEN_DRAGON_HATCH_LEVEL = 100;

    /** One pet ability rendered in the pet tooltip. {@code active} marks a currently running effect. */
    public record Ability(String name, List<String> lines, boolean active) {
    }

    private final String displayName;
    private final String texture;
    private final SkillType skillType;
    private final int maxLevel;
    private final Set<Rarity> rarities;
    private final Rarity defaultRarity;

    PetType(String displayName, String texture, SkillType skillType, int maxLevel,
            Set<Rarity> rarities, Rarity defaultRarity) {
        this.displayName = displayName;
        this.texture = texture;
        this.skillType = skillType;
        this.maxLevel = maxLevel;
        this.rarities = rarities;
        this.defaultRarity = defaultRarity;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getTexture() {
        return texture;
    }

    public SkillType getSkillType() {
        return skillType;
    }

    public int getMaxLevel() {
        return maxLevel;
    }

    public Set<Rarity> getRarities() {
        return rarities;
    }

    public Rarity getDefaultRarity() {
        return defaultRarity;
    }

    public boolean supports(Rarity rarity) {
        return rarities.contains(rarity);
    }

    /** Golden Dragon levels 1-99 are a dormant egg with no stats or perks. */
    public boolean isEgg(int level) {
        return this == GOLDEN_DRAGON && level < GOLDEN_DRAGON_HATCH_LEVEL;
    }

    public boolean isHatched(int level) {
        return !isEgg(level);
    }

    public String itemDisplayName(int level) {
        return isEgg(level) ? "Golden Dragon Egg" : displayName;
    }

    /**
     * Direct per-level stats of the pet (the lines shown in tooltips before abilities).
     * Values are exact (not rounded); tooltips floor them while real stats keep the fraction.
     */
    public Map<Stats, Double> baseStats(Rarity rarity, int level) {
        Map<Stats, Double> stats = new EnumMap<>(Stats.class);
        if (level <= 0 || !isHatched(level)) return stats;
        switch (this) {
            case ENDER_DRAGON -> {
                put(stats, Stats.STRENGTH, 0.5 * level);
                put(stats, Stats.CRITICAL_CHANCE, 0.1 * level);
                put(stats, Stats.CRITICAL_DAMAGE, 0.5 * level);
            }
            case GOLDEN_DRAGON -> {
                put(stats, Stats.STRENGTH, 0.25 * level);
                put(stats, Stats.ATTACK_SPEED, 0.25 * level);
            }
            case BABY_YETI -> {
                put(stats, Stats.STRENGTH, 0.5 * level);
                put(stats, Stats.FISHING_SPEED, 0.5 * level);
                put(stats, Stats.SEA_CREATURE_CHANCE, 0.05 * level);
                if (rarity == Rarity.MYTHIC) put(stats, Stats.COLD_RESISTANCE, 0.1 * level);
            }
            case WOLF -> {
                put(stats, Stats.HEALTH, 0.5 * level);
                put(stats, Stats.TRUE_DEFENSE, 0.1 * level);
                put(stats, Stats.CRITICAL_DAMAGE, 0.1 * level);
                put(stats, Stats.SPEED, 0.2 * level);
            }
            case TIGER -> {
                put(stats, Stats.STRENGTH, 5.0 + 0.1 * level);
                put(stats, Stats.CRITICAL_CHANCE, 0.05 * level);
                put(stats, Stats.CRITICAL_DAMAGE, 0.5 * level);
                put(stats, Stats.FEROCITY, 0.25 * level);
            }
            case ELEPHANT -> {
                put(stats, Stats.HEALTH, 1.0 * level);
                put(stats, Stats.INTELLIGENCE, 0.75 * level);
                if (rarity == Rarity.MYTHIC) put(stats, Stats.FARMING_FORTUNE, 0.5 * level);
            }
        }
        return stats;
    }

    // ------------------------------------------------------------------
    // Ability scaling helpers (shared by PetBonuses and the tooltip text)
    // ------------------------------------------------------------------

    /** Ender Dragon Superior: percent of all Combat stats per level (Legendary only). */
    public double superiorPercentPerLevel(Rarity rarity) {
        return (this == ENDER_DRAGON && rarity == Rarity.LEGENDARY) ? 0.1 : 0.0;
    }

    public double aotdDamagePerLevel() {
        return this == ENDER_DRAGON ? 0.5 : 0.0;
    }

    public double aotdStrengthPerLevel() {
        return this == ENDER_DRAGON ? 0.3 : 0.0;
    }

    /** Baby Yeti Yeti Fury: Damage/Intelligence granted per level (also cooldown reduction percent per level). */
    public double yetiFuryPerLevel(Rarity rarity) {
        if (this != BABY_YETI) return 0.0;
        return switch (rarity) {
            case COMMON -> 0.5;
            case UNCOMMON, RARE -> 0.75;
            case EPIC, LEGENDARY -> 1.0;
            case MYTHIC -> 1.5;
            default -> 0.0;
        };
    }

    public double yetiFuryCooldownPerLevel(Rarity rarity) {
        if (this != BABY_YETI) return 0.0;
        return switch (rarity) {
            case COMMON -> 0.2;
            case UNCOMMON, RARE -> 0.35;
            case EPIC, LEGENDARY -> 0.5;
            case MYTHIC -> 0.75;
            default -> 0.0;
        };
    }

    public double coldBreezePerLevel(Rarity rarity) {
        if (this != BABY_YETI) return 0.0;
        return switch (rarity) {
            case RARE -> 0.1;
            case EPIC, LEGENDARY, MYTHIC -> 0.2;
            default -> 0.0;
        };
    }

    public double frostyFamiliarityPerLevel(Rarity rarity) {
        return (this == BABY_YETI && (rarity == Rarity.LEGENDARY || rarity == Rarity.MYTHIC)) ? 0.1 : 0.0;
    }

    public double familyGatheringTrackingPerLevel(Rarity rarity) {
        return (this == BABY_YETI && rarity == Rarity.MYTHIC) ? 0.1 : 0.0;
    }

    public double alphaDogPerLevel(Rarity rarity) {
        if (this != WOLF) return 0.0;
        return switch (rarity) {
            case COMMON -> 0.1;
            case UNCOMMON, RARE -> 0.2;
            case EPIC, LEGENDARY -> 0.3;
            default -> 0.0;
        };
    }

    /** Wolf Pack Leader: Crit Damage % per nearby wolf per level (0 below Rare). */
    public double packLeaderPerLevel(Rarity rarity) {
        if (this != WOLF) return 0.0;
        return switch (rarity) {
            case RARE -> 0.1;
            case EPIC, LEGENDARY -> 0.15;
            default -> 0.0;
        };
    }

    public double combatWisdomPerLevel(Rarity rarity) {
        return (this == WOLF && rarity == Rarity.LEGENDARY) ? 0.3 : 0.0;
    }

    /** Tiger Merciless Swipe: multiplicative Ferocity bonus percent per level. */
    public double mercilessSwipePerLevel(Rarity rarity) {
        if (this != TIGER) return 0.0;
        return switch (rarity) {
            case COMMON -> 0.1;
            case UNCOMMON, RARE -> 0.2;
            case EPIC, LEGENDARY -> 0.3;
            default -> 0.0;
        };
    }

    public double hemorrhagePerLevel(Rarity rarity) {
        if (this != TIGER) return 0.0;
        return switch (rarity) {
            case RARE -> 0.3;
            case EPIC, LEGENDARY -> 0.55;
            default -> 0.0;
        };
    }

    public double apexPredatorPerLevel(Rarity rarity) {
        return (this == TIGER && rarity == Rarity.LEGENDARY) ? 1.0 : 0.0;
    }

    /** Elephant Stomp: Defense per 100 Speed per level. */
    public double stompPerLevel(Rarity rarity) {
        if (this != ELEPHANT) return 0.0;
        return switch (rarity) {
            case COMMON, UNCOMMON, RARE -> 0.15;
            case EPIC, LEGENDARY, MYTHIC -> 0.2;
            default -> 0.0;
        };
    }

    public double walkingFortressPerLevel(Rarity rarity) {
        return (this == ELEPHANT && rarity.ordinal() >= Rarity.RARE.ordinal()) ? 0.01 : 0.0;
    }

    public double trunkEfficiencyPerLevel(Rarity rarity) {
        return (this == ELEPHANT && rarity.ordinal() >= Rarity.LEGENDARY.ordinal()) ? 1.5 : 0.0;
    }

    public double abundantHarvestPerLevel(Rarity rarity) {
        return (this == ELEPHANT && rarity == Rarity.MYTHIC) ? 0.2 : 0.0;
    }

    /** Golden Dragon Gold's Power: percent per level (5.05% at 101, 10% at 200). */
    public double goldsPowerPercent(int level) {
        return this == GOLDEN_DRAGON ? 0.05 * level : 0.0;
    }

    public double shiningScalesStrengthPerDigit() {
        return this == GOLDEN_DRAGON ? 15.0 : 0.0;
    }

    /** Golden Dragon Dragon's Greed: percent Strength per 5 Magic Find (per level: +0.0025%). */
    public double dragonsGreedPer5MfPercent(int level) {
        return this == GOLDEN_DRAGON ? 0.0025 * level : 0.0;
    }

    /** Golden Dragon Legendary Treasure: percent Damage per 1M bank coins (per level: +0.00125%). */
    public double legendaryTreasurePerMillionPercent(int level) {
        return this == GOLDEN_DRAGON ? 0.00125 * level : 0.0;
    }

    // ------------------------------------------------------------------
    // Ability tooltip text
    // ------------------------------------------------------------------

    public List<Ability> abilities(SkyblockPlayer player, Rarity rarity, int level) {
        List<Ability> list = new ArrayList<>();
        if (level <= 0 || !isHatched(level)) return list;
        switch (this) {
            case ENDER_DRAGON -> {
                add(list, "End Strike",
                        List.of("<gray>Deal <red>+" + PetFormat.fmt(2.0 * level)
                                + "% <gray>more damage to <dark_aqua>Ender <gray>mobs."), false);
                boolean aotd = PetConditions.holdingAotd(player);
                add(list, "One with the Dragons", List.of(
                        "<gray>Buffs the <yellow>Aspect of the Dragons <gray>sword by",
                        "<red>+" + PetFormat.fmt(aotdDamagePerLevel() * level) + " Damage <gray>and <red>+"
                                + PetFormat.fmt(aotdStrengthPerLevel() * level) + " Strength<gray>."
                ), aotd);
                if (superiorPercentPerLevel(rarity) > 0) {
                    add(list, "Superior", List.of(
                            "<gray>Increases all <red>Combat Stats <gray>by <red>+"
                                    + PetFormat.fmt(superiorPercentPerLevel(rarity) * level) + "%<gray>."
                    ), true);
                }
            }
            case GOLDEN_DRAGON -> {
                add(list, "Gold's Power", List.of(
                        "<gray>Increase the potency of <gold>Midas' Sword <gray>and",
                        "<gold>Midas Staff's <gray>Greed Ability by <red>+"
                                + PetFormat.fmt(goldsPowerPercent(level)) + "%<gray>."
                ), false);

                double scalesStr = shiningScalesStrengthPerDigit() * PetConditions.goldDigits(player);
                add(list, "Shining Scales", List.of(
                        "<gray>Grants <red>+15 ❁ Strength <gray>to your pet for each",
                        "<gray>digit in your <gold>Gold Collection<gray>. <dark_gray>(Max 100M collection)",
                        "<gray>Current bonus: <red>+" + PetFormat.fmt(scalesStr) + " ❁ Strength"
                ), scalesStr > 0);

                double magicFind = Math.max(0.0,
                        player == null ? 0.0 : player.playerStat(Stats.MAGIC_FIND));
                double per5 = dragonsGreedPer5MfPercent(level);
                double greedMax = per5 * 10.0;
                double greedNow = Math.min(magicFind, 50.0) / 5.0 * per5;
                add(list, "Dragon's Greed", List.of(
                        "<gray>Grants <red>+" + PetFormat.fmt(per5) + "% ❁ Strength <gray>per <aqua>5 ✯ Magic Find<gray>.",
                        "<dark_gray>(Max +" + PetFormat.fmt(greedMax) + "%)",
                        "<gray>Current bonus: <red>+" + PetFormat.fmt(greedNow) + "% ❁ Strength"
                ), greedNow > 0);

                double bank = PetConditions.bankCoins(player);
                double perMillion = legendaryTreasurePerMillionPercent(level);
                double treasureMax = perMillion * 1000.0;
                double treasureNow = Math.min(bank, PetConditions.BANK_CAP) / 1_000_000.0 * perMillion;
                add(list, "Legendary Treasure", List.of(
                        "<gray>Gain <red>+" + PetFormat.fmt(perMillion) + "% ❁ Damage <gray>for every million",
                        "<gray>coins in your bank. <dark_gray>(Max +" + PetFormat.fmt(treasureMax) + "%)",
                        "<gray>Current bonus: <red>+" + PetFormat.fmt(treasureNow) + "% ❁ Damage"
                ), treasureNow > 0);

                add(list, "Symbiosis", List.of(
                        "<gray>If you own a level 200 Golden Dragon, gain",
                        "<gold>+5 coins <gray>per monster kill for every other",
                        "<gray>unique maxed <red>Combat Pet <gray>that you own."
                ), false);
            }
            case BABY_YETI -> {
                double fury = yetiFuryPerLevel(rarity) * level;
                double cooldown = yetiFuryCooldownPerLevel(rarity) * level;
                add(list, "Yeti Fury", List.of(
                        "<gray>Buffs the <aqua>Yeti Sword <gray>by <red>+" + PetFormat.fmt(fury) + " Damage <gray>and",
                        "<aqua>+" + PetFormat.fmt(fury) + " ✎ Intelligence <gray>and reduces its",
                        "<gray>cooldown by <red>" + PetFormat.fmt(cooldown) + "%<gray>."
                ), false);
                if (coldBreezePerLevel(rarity) > 0) {
                    boolean jerry = PetConditions.inJerrysWorkshop(player);
                    add(list, "Cold Breeze", List.of(
                            "<gray>Increases <red>Combat Stats <gray>and <aqua>Fishing Stats <gray>by",
                            "<red>+" + PetFormat.fmt(coldBreezePerLevel(rarity) * level)
                                    + "% <gray>while on <white>Jerry's Workshop<gray>."
                    ), jerry);
                }
                if (frostyFamiliarityPerLevel(rarity) > 0) {
                    add(list, "Frosty Familiarity", List.of(
                            "<gray>Grants <aqua>+" + PetFormat.fmt(frostyFamiliarityPerLevel(rarity) * level)
                                    + " ✯ Magic Find <gray>against",
                            "<white>Winter Sea Creatures<gray>."
                    ), false);
                }
                if (familyGatheringTrackingPerLevel(rarity) > 0) {
                    boolean jerry = PetConditions.inJerrysWorkshop(player);
                    add(list, "Family Gathering", List.of(
                            "<gray>Grants <light_purple>+" + PetFormat.fmt(familyGatheringTrackingPerLevel(rarity) * level)
                                    + " ❃ Tracking <gray>while on <white>Jerry's Workshop<gray>."
                    ), jerry);
                }
            }
            case WOLF -> {
                add(list, "Alpha Dog", List.of(
                        "<gray>Take <red>" + PetFormat.fmt(alphaDogPerLevel(rarity) * level)
                                + "% <gray>less damage from <white>wolves<gray>."
                ), false);
                if (packLeaderPerLevel(rarity) > 0) {
                    int wolves = PetConditions.nearbyWolves(player, PetConditions.PACK_RADIUS);
                    double perWolf = packLeaderPerLevel(rarity) * level;
                    List<String> lines = new ArrayList<>();
                    lines.add("<gray>Gain <red>+" + PetFormat.fmt(perWolf) + "% ☠ Crit Damage <gray>for every nearby");
                    lines.add("<gray>wolf. <dark_gray>(Max 10 wolves)");
                    if (wolves > 0) {
                        lines.add("<green>✔ +" + PetFormat.fmt(perWolf * wolves) + "% ☠ Crit Damage <gray>from <white>"
                                + wolves + " <gray>nearby " + (wolves == 1 ? "wolf" : "wolves") + ".");
                    }
                    add(list, "Pack Leader", lines, wolves > 0);
                }
                if (combatWisdomPerLevel(rarity) > 0) {
                    add(list, "Combat Wisdom Boost", List.of(
                            "<gray>Grants <dark_aqua>+" + PetFormat.fmt(combatWisdomPerLevel(rarity) * level)
                                    + " ☯ Combat Wisdom<gray>."
                    ), true);
                }
            }
            case TIGER -> {
                add(list, "Merciless Swipe", List.of(
                        "<gray>Gain <red>+" + PetFormat.fmt(mercilessSwipePerLevel(rarity) * level)
                                + "% ⫽ Ferocity<gray>."
                ), true);
                if (hemorrhagePerLevel(rarity) > 0) {
                    add(list, "Hemorrhage", List.of(
                            "<gray>Melee attacks reduce healing by",
                            "<red>" + PetFormat.fmt(hemorrhagePerLevel(rarity) * level) + "% <gray>for <white>10 seconds<gray>."
                    ), false);
                }
                if (apexPredatorPerLevel(rarity) > 0) {
                    add(list, "Apex Predator", List.of(
                            "<gray>Deal <red>+" + PetFormat.fmt(apexPredatorPerLevel(rarity) * level)
                                    + "% <gray>damage against targets with",
                            "<gray>no other mobs within <white>15 blocks<gray>."
                    ), false);
                }
            }
            case ELEPHANT -> {
                add(list, "Stomp", List.of(
                        "<gray>Gain <green>+" + PetFormat.fmt(stompPerLevel(rarity) * level)
                                + " ❈ Defense <gray>for every <white>100 ✦ Speed<gray>."
                ), true);
                if (walkingFortressPerLevel(rarity) > 0) {
                    add(list, "Walking Fortress", List.of(
                            "<gray>Gain <red>+" + PetFormat.fmt(walkingFortressPerLevel(rarity) * level)
                                    + " ❤ Health <gray>for every <green>10 ❈ Defense<gray>."
                    ), true);
                }
                if (trunkEfficiencyPerLevel(rarity) > 0) {
                    add(list, "Trunk Efficiency", List.of(
                            "<gray>Grants <gold>+" + PetFormat.fmt(trunkEfficiencyPerLevel(rarity) * level)
                                    + " ☘ Farming Fortune<gray>,",
                            "<gray>which increases your chance for",
                            "<gray>multiple drops."
                    ), true);
                }
                if (abundantHarvestPerLevel(rarity) > 0) {
                    add(list, "Abundant Harvest", List.of(
                            "<gray>Earn <gold>+" + PetFormat.fmt(abundantHarvestPerLevel(rarity) * level)
                                    + "% ✿ Sowdust <gray>while farming."
                    ), false);
                }
            }
        }
        return list;
    }

    private static void add(List<Ability> list, String name, List<String> lines, boolean active) {
        list.add(new Ability(name, lines, active));
    }

    private static void put(Map<Stats, Double> stats, Stats stat, double value) {
        if (value != 0.0) stats.put(stat, value);
    }
}
