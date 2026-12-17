package fun.ascent.skyblock.player.combat;

import fun.ascent.skyblock.enchantment.EnchantmentNBT;
import fun.ascent.skyblock.enchantment.EnchantmentRegistry;
import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.entity.EntityType;
import net.minestom.server.item.ItemStack;

public class CombatCalculator {

    public static CombatResult playerHitsMob(SkyblockPlayer player, SkyblockMobEntity mob, ItemStack held, boolean isFirstHit) {
        // Base damage (1 bare hand + weapon DAMAGE stat, already summed in Stats.DAMAGE)
        double weaponDamage = Math.max(0.0, playerStat(player, Stats.DAMAGE));
        double strength = playerStat(player, Stats.STRENGTH);
        double critChance = Math.max(0.0, Math.min(100.0, playerStat(player, Stats.CRITICAL_CHANCE)));
        double critDamage = playerStat(player, Stats.CRITICAL_DAMAGE);
        double defense = mob.baseStat(Stats.DEFENSE);

        int criticalLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.CRITICAL);
        if (criticalLevel > 0) {
            critDamage += (criticalLevel * 10.0);
        }

        boolean isCrit = critChance >= 100.0 || Math.random() * 100.0 < critChance;

        double enchantBoost = 0.0;
        // Combat skill: +0.04 additive damage multiplier (4%) per Combat level.
        try {
            if (player.getSkillData() != null) {
                int combatLevel = player.getSkillData().getLevel(fun.ascent.skyblock.player.skill.SkillType.COMBAT);
                if (combatLevel > 0) enchantBoost += combatLevel * 0.04;
            }
        } catch (Exception ignored) {}

        int sharpnessLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.SHARPNESS);
        if (sharpnessLevel > 0) {
            enchantBoost += getSharpnessBoost(sharpnessLevel);
        }

        int firstStrikeLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.FIRST_STRIKE);
        if (firstStrikeLevel > 0 && isFirstHit) {
            enchantBoost += (firstStrikeLevel * 0.25);
        }

        int tripleStrikeLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.TRIPLE_STRIKE);
        if (tripleStrikeLevel > 0) {
            int hits = CombatListener.getHitCount(mob.getUuid());
            if (hits < 3) {
                enchantBoost += (tripleStrikeLevel * 0.10);
            }
        }

        int giantKillerLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.GIANT_KILLER);
        if (giantKillerLevel > 0) {
            double playerMax = player.maxStat(Stats.HEALTH);
            double targetMax = mob.baseStat(Stats.HEALTH);
            if (targetMax > playerMax) {
                double extraPct = ((targetMax - playerMax) / playerMax) * 100.0;
                double multiplier = giantKillerMultiplier(giantKillerLevel);
                double maxCap = giantKillerCap(giantKillerLevel);
                enchantBoost += Math.min(extraPct * multiplier, maxCap) / 100.0;
            }
        }

        int executeLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.EXECUTE);
        if (executeLevel > 0) {
            double maxH = mob.baseStat(Stats.HEALTH);
            double curH = mob.getHealth();
            if (maxH > 0) {
                double missingPct = ((maxH - curH) / maxH) * 100.0;
                enchantBoost += (missingPct * executeLevel * 0.2) / 100.0;
            }
        }

        int prosecuteLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.PROSECUTE);
        if (prosecuteLevel > 0) {
            double maxH = mob.baseStat(Stats.HEALTH);
            double curH = mob.getHealth();
            if (maxH > 0) {
                double healthPct = (curH / maxH) * 100.0;
                enchantBoost += (healthPct * prosecuteLevel * 0.1) / 100.0;
            }
        }

        int smiteLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.SMITE);
        if (smiteLevel > 0 && isUndead(mob.getEntityType())) {
            enchantBoost += (smiteLevel * 0.08);
        }

        int enderSlayerLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.ENDER_SLAYER);
        if (enderSlayerLevel > 0 && isEndMob(mob.getEntityType())) {
            enchantBoost += (enderSlayerLevel * 0.12);
        }

        int cubismLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.CUBISM);
        if (cubismLevel > 0 && isCubismMob(mob.getEntityType())) {
            enchantBoost += (cubismLevel * 0.10);
        }

        int baneLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.BANE_OF_ARTHROPODS);
        if (baneLevel > 0 && isArthropod(mob.getEntityType())) {
            enchantBoost += (baneLevel * 0.08);
        }

        int impalingLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.IMPALING);
        if (impalingLevel > 0 && isAquatic(mob.getEntityType())) {
            enchantBoost += (impalingLevel * 0.12);
        }

        int lethalityLevel = EnchantmentNBT.getEnchantmentLevel(held, EnchantmentRegistry.LETHALITY);
        if (lethalityLevel > 0) {
            int stacks = CombatListener.incrementLethality(mob.getUuid());
            double defenseReduction = Math.min(1.0, stacks * lethalityLevel * 0.03);
            defense *= (1.0 - defenseReduction);
        }

        double damage = computeMeleeDamage(weaponDamage, strength, critDamage, isCrit, defense, enchantBoost);
        return new CombatResult(damage, isCrit);
    }

    /**
     * Hypixel melee damage formula:
     * damage = (5 + weapon damage) * (1 + Strength/100) * critMultiplier
     *          * (1 + additive bonuses) * (1 - Defense/(Defense+100)).
     */
    public static double computeMeleeDamage(double baseDamage, double strength,
                                            double critDamage, boolean isCrit,
                                            double targetDefense, double enchantBoost) {
        // Hypixel: (5 + WeaponDamage) * (1 + Strength/100) * crit * additive * defense
        double damage = (5.0 + Math.max(0.0, baseDamage)) * (1.0 + strength / 100.0);
        if (isCrit) damage *= 1.0 + critDamage / 100.0;
        damage *= 1.0 + enchantBoost;
        damage = applyDefenseReduction(damage, targetDefense);
        return Math.max(1.0, damage);
    }

    /** Defense reduction: damage * (1 - Defense/(Defense+100)) = damage * 100/(Defense+100). */
    public static double applyDefenseReduction(double damage, double defense) {
        if (defense <= 0) return damage;
        return damage * (1.0 - defense / (defense + 100.0));
    }

    /** True Defense reduction applies only to True Damage: damage * (1 - TD/(TD+100)). */
    public static double applyTrueDefenseReduction(double trueDamage, double trueDefense) {
        if (trueDefense <= 0) return trueDamage;
        return trueDamage * (1.0 - trueDefense / (trueDefense + 100.0));
    }

    /** Ability Damage multiplies ability base damage: base * (1 + AbilityDamage/100). */
    public static double applyAbilityDamage(double baseAbilityDamage, double abilityDamage) {
        return Math.max(0.0, baseAbilityDamage) * (1.0 + Math.max(0.0, abilityDamage) / 100.0);
    }

    public static double abilityDamage(SkyblockPlayer player, double baseAbilityDamage) {
        return applyAbilityDamage(baseAbilityDamage, playerStat(player, Stats.ABILITY_DAMAGE));
    }

    /**
     * Hypixel ability damage:
     * base * (1 + Intelligence/100 * abilityScaling) * (1 + AbilityDamage/100).
     */
    public static double abilityDamage(SkyblockPlayer player, double baseAbilityDamage, double abilityScaling) {
        double intelligence = Math.max(0.0, playerStat(player, Stats.INTELLIGENCE));
        double withInt = Math.max(0.0, baseAbilityDamage) * (1.0 + intelligence / 100.0 * abilityScaling);
        return applyAbilityDamage(withInt, playerStat(player, Stats.ABILITY_DAMAGE));
    }

    /** Regular mob hit reduced by Defense plus any True Damage stat reduced by True Defense. */
    public static CombatResult mobHitsPlayer(SkyblockMobEntity mob, SkyblockPlayer player) {
        double defense = playerStat(player, Stats.DEFENSE);
        double trueDefense = playerStat(player, Stats.TRUE_DEFENSE);
        double regular = applyDefenseReduction(Math.max(0.0, mob.baseStat(Stats.DAMAGE)), defense);
        double truePart = applyTrueDefenseReduction(Math.max(0.0, mob.baseStat(Stats.TRUE_DAMAGE)), trueDefense);
        double total = regular + truePart;
        if (mob.baseStat(Stats.DAMAGE) > 0 || mob.baseStat(Stats.TRUE_DAMAGE) > 0) {
            total = Math.max(1.0, total);
        }
        return new CombatResult(total, false);
    }

    private static double getSharpnessBoost(int level) {
        if (level == 1) return 0.05;
        if (level == 2) return 0.10;
        if (level == 3) return 0.15;
        if (level == 4) return 0.20;
        if (level == 5) return 0.30;
        if (level == 6) return 0.45;
        if (level >= 7) return 0.65;
        return 0.0;
    }

    private static double giantKillerMultiplier(int level) {
        if (level == 1) return 0.1;
        if (level == 2) return 0.2;
        if (level == 3) return 0.3;
        if (level == 4) return 0.4;
        if (level == 5) return 0.6;
        if (level == 6) return 0.9;
        if (level >= 7) return 1.2;
        return 0.0;
    }

    private static double giantKillerCap(int level) {
        if (level == 1) return 5.0;
        if (level == 2) return 10.0;
        if (level == 3) return 15.0;
        if (level == 4) return 20.0;
        if (level == 5) return 30.0;
        if (level == 6) return 45.0;
        if (level >= 7) return 65.0;
        return 0.0;
    }

    private static boolean isUndead(EntityType type) {
        return type == EntityType.ZOMBIE || type == EntityType.SKELETON || type == EntityType.WITHER_SKELETON || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.ZOMBIFIED_PIGLIN || type == EntityType.STRAY;
    }

    private static boolean isEndMob(EntityType type) {
        return type == EntityType.ENDERMAN || type == EntityType.ENDERMITE || type == EntityType.ENDER_DRAGON;
    }

    private static boolean isCubismMob(EntityType type) {
        return type == EntityType.SLIME || type == EntityType.MAGMA_CUBE || type == EntityType.CREEPER;
    }

    private static boolean isArthropod(EntityType type) {
        return type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER
                || type == EntityType.SILVERFISH || type == EntityType.ENDERMITE
                || type == EntityType.BEE;
    }

    private static boolean isAquatic(EntityType type) {
        return type == EntityType.DROWNED || type == EntityType.GUARDIAN
                || type == EntityType.ELDER_GUARDIAN || type == EntityType.SQUID
                || type == EntityType.GLOW_SQUID || type == EntityType.COD
                || type == EntityType.SALMON || type == EntityType.TROPICAL_FISH
                || type == EntityType.PUFFERFISH || type == EntityType.AXOLOTL
                || type == EntityType.TURTLE || type == EntityType.DOLPHIN;
    }

    private static double playerStat(SkyblockPlayer player, Stats stat) {
        return player.playerStat(stat);
    }

    public record CombatResult(double damage, boolean isCrit) {
        public float damageFloat() {
            return (float) damage;
        }
    }
}
