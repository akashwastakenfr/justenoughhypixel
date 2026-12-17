package fun.ascent.skyblock.slayer;

import fun.ascent.skyblock.item.Rarity;
import net.minestom.server.item.Material;

import java.util.Arrays;

/**
 * One independently rolled Slayer boss drop. Arrays are indexed by tier - 1.
 * Rates are base percentages before Magic Find.
 */
public record SlayerDrop(
        String itemId,
        String displayName,
        Material fallbackMaterial,
        Rarity fallbackRarity,
        int minTier,
        int[] minAmounts,
        int[] maxAmounts,
        double[] chances,
        int requiredSlayerLevel,
        boolean dye
) {
    public static final int TIERS = 5;

    public SlayerDrop {
        minAmounts = pad(minAmounts);
        maxAmounts = pad(maxAmounts);
        chances = pad(chances);
    }

    private static int[] pad(int[] values) {
        int[] out = new int[TIERS];
        if (values != null) System.arraycopy(values, 0, out, 0, Math.min(values.length, TIERS));
        return out;
    }

    private static double[] pad(double[] values) {
        double[] out = new double[TIERS];
        if (values != null) System.arraycopy(values, 0, out, 0, Math.min(values.length, TIERS));
        return out;
    }

    public boolean availableAt(int tier) {
        if (tier < minTier || tier < 1 || tier > TIERS) return false;
        int i = tier - 1;
        return maxAmounts[i] > 0 && minAmounts[i] > 0 && chances[i] > 0.0;
    }

    public double baseChanceAt(int tier) {
        return tier < 1 || tier > TIERS ? 0.0 : chances[tier - 1];
    }

    public int minAmountAt(int tier) {
        return tier < 1 || tier > TIERS ? 0 : minAmounts[tier - 1];
    }

    public int maxAmountAt(int tier) {
        return tier < 1 || tier > TIERS ? 0 : maxAmounts[tier - 1];
    }

    public int rollAmount(int tier) {
        int min = Math.max(1, minAmountAt(tier));
        int max = Math.max(min, maxAmountAt(tier));
        if (min == max) return min;
        return min + (int) (Math.random() * (max - min + 1));
    }

    /** Highest unmodified chance across all tiers, used for loot quality messages. */
    public double peakChance() {
        return Arrays.stream(chances).max().orElse(0.0);
    }
}
