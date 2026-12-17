package fun.ascent.skyblock.slayer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/** Static content checks for Slayer tables; also runnable as a standalone probe. */
public final class SlayerContentProbe {

    private static final Logger LOGGER = LoggerFactory.getLogger(SlayerContentProbe.class);

    private SlayerContentProbe() {
    }

    public static List<String> validate() {
        List<String> errors = new ArrayList<>();
        for (SlayerType type : SlayerType.values()) {
            long[] thresholds = new long[SlayerType.MAX_LEVEL];
            for (int lvl = 1; lvl <= SlayerType.MAX_LEVEL; lvl++) {
                thresholds[lvl - 1] = type.xpForLevel(lvl);
                if (lvl > 1 && thresholds[lvl - 1] <= thresholds[lvl - 2]) {
                    errors.add(type + " level thresholds are not strictly increasing at " + lvl);
                }
                if (type.statRewardForLevel(lvl).isEmpty()) {
                    errors.add(type + " level " + lvl + " has no stat reward");
                }
                if (type.skyblockXpReward(lvl) <= 0) {
                    errors.add(type + " level " + lvl + " has no SkyBlock XP reward");
                }
            }
            for (int tier = 1; tier <= SlayerType.MAX_TIER; tier++) {
                SlayerTier data = type.tier(tier);
                if (data.tier() != tier) errors.add(type + " tier mismatch at " + tier);
                if (data.requiredCombatXp() <= 0) errors.add(type + " tier " + tier + " missing Combat XP requirement");
                if (data.health() <= 0 || data.damage() <= 0) errors.add(type + " tier " + tier + " invalid stats");
                if (data.coinCost() <= 0) errors.add(type + " tier " + tier + " invalid cost");
                if (tier > 1 && data.requiredCombatXp() < type.tier(tier - 1).requiredCombatXp()) {
                    errors.add(type + " tier " + tier + " Combat XP requirement should not decrease");
                }
                if (tier > 1 && data.coinCost() < type.tier(tier - 1).coinCost()) {
                    errors.add(type + " tier " + tier + " cost should not decrease");
                }
                if (data.abilities() == null || data.abilities().length == 0) {
                    errors.add(type + " tier " + tier + " has no abilities");
                }
            }
            boolean hasGuaranteedToken = type.drops().stream().anyMatch(d -> d.availableAt(1) && d.baseChanceAt(1) >= 100.0);
            if (!hasGuaranteedToken) errors.add(type + " missing 100% Tier I token drop");
            for (SlayerDrop drop : type.drops()) {
                if (drop.minAmounts().length != SlayerDrop.TIERS
                        || drop.maxAmounts().length != SlayerDrop.TIERS
                        || drop.chances().length != SlayerDrop.TIERS) {
                    errors.add(type + " drop " + drop.itemId() + " arrays must have 5 tiers");
                }
                if (drop.availableAt(5) && drop.minAmountAt(5) > drop.maxAmountAt(5)) {
                    errors.add(type + " drop " + drop.itemId() + " min amount exceeds max");
                }
            }
        }
        // Pinned official values (2026-12-17, SkyBlock 0.28).
        expect(errors, SlayerType.ZOMBIE, 1, 2_000, 100, 500, 15, 5);
        expect(errors, SlayerType.ZOMBIE, 5, 100_000, 10_000, 10_000_000, 2_400, 1_500);
        expect(errors, SlayerType.SPIDER, 1, 2_000, 250, 2_500, 40, 5);
        expect(errors, SlayerType.SPIDER, 5, 100_000, 10_000, 10_000_000, 2_200, 0);
        expect(errors, SlayerType.WOLF, 1, 2_000, 750, 10_000, 200, 5);
        expect(errors, SlayerType.WOLF, 5, 100_000, 20_000, 60_000_000, 1_500, 1_500);
        if (SlayerType.SPIDER.tier(5).phaseTwoHealth() != 20_000_000
                || SlayerType.SPIDER.tier(5).phaseTwoDamage() != 4_400) {
            errors.add("Spider Tier V Conjoined Brood stats mismatch");
        }
        return errors;
    }

    private static void expect(List<String> errors, SlayerType type, int tier, long cost, long combatXp,
                               double health, double damage, long slayerXp) {
        SlayerTier data = type.tier(tier);
        if (data.coinCost() != cost || data.requiredCombatXp() != combatXp
                || data.health() != health || data.damage() != damage || data.slayerXpReward() != slayerXp) {
            errors.add(type + " tier " + tier + " official values mismatch");
        }
    }

    public static void logValidation() {
        List<String> errors = validate();
        if (errors.isEmpty()) {
            LOGGER.info("[Slayer] Content probe OK: 3 lines, 9 levels, 5 boss tiers.");
        } else {
            LOGGER.warn("[Slayer] Content probe found {} issue(s): {}", errors.size(), errors);
        }
    }

    public static void main(String[] args) {
        List<String> errors = validate();
        if (errors.isEmpty()) {
            System.out.println("SLAYER_PROBE_OK lines=3 levels=9 tiers=5");
        } else {
            errors.forEach(System.out::println);
            throw new IllegalStateException("Slayer content probe failed: " + errors.size());
        }
    }
}
