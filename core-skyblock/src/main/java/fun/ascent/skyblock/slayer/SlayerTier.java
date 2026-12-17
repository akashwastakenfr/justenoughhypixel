package fun.ascent.skyblock.slayer;

/**
 * Exact per-tier Slayer boss/quest data (Hypixel SkyBlock 0.28, 2026-12-17 wiki).
 * Spider Tier V transforms into Conjoined Brood as a second phase; the second
 * phase grants the 1,500 Slayer XP reward.
 */
public record SlayerTier(
        int tier,
        int bossLevel,
        long coinCost,
        long requiredCombatXp,
        double health,
        double damage,
        double trueDamage,
        long slayerXpReward,
        String bossName,
        String phaseTwoName,
        int phaseTwoBossLevel,
        double phaseTwoHealth,
        double phaseTwoDamage,
        double phaseTwoTrueDamage,
        String[] abilities
) {
    public static SlayerTier single(int tier, int bossLevel, long coinCost, long requiredCombatXp,
                                    double health, double damage, double trueDamage,
                                    long slayerXpReward, String bossName, String... abilities) {
        return new SlayerTier(tier, bossLevel, coinCost, requiredCombatXp, health, damage, trueDamage,
                slayerXpReward, bossName, null, 0, 0.0, 0.0, 0.0, abilities);
    }

    public boolean hasPhaseTwo() {
        return phaseTwoName != null;
    }

    public String nameForPhase(int phase) {
        return phase >= 2 && phaseTwoName != null ? phaseTwoName : bossName;
    }

    public int levelForPhase(int phase) {
        return phase >= 2 && phaseTwoName != null ? phaseTwoBossLevel : bossLevel;
    }

    public double healthForPhase(int phase) {
        if (phase >= 2 && phaseTwoName != null) return phaseTwoHealth;
        return health;
    }

    public double damageForPhase(int phase) {
        if (phase >= 2 && phaseTwoName != null) return phaseTwoDamage;
        return damage;
    }

    public double trueDamageForPhase(int phase) {
        if (phase >= 2 && phaseTwoName != null) return phaseTwoTrueDamage;
        return trueDamage;
    }
}
