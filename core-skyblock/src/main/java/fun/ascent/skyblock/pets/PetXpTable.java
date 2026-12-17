package fun.ascent.skyblock.pets;

import fun.ascent.skyblock.item.Rarity;

/**
 * Exact Hypixel SkyBlock pet XP tables (source: hypixelskyblock.minecraft.wiki, Dec 2026).
 *
 * <p>Index 0 of each raw table is level 1 (0 XP); index {@code n} is the XP needed to
 * go from level {@code n} to level {@code n + 1}. Cumulative tables are indexed by
 * level (1..100), extended to 101..200 for the Golden Dragon (1,886,700 XP per level).</p>
 */
public final class PetXpTable {

    /** XP required for every Golden Dragon level from 100 to 200. */
    public static final double GOLDEN_DRAGON_LEVEL_XP = 1_886_700.0;

    private static final double[] COMMON = {
            0, 100, 110, 120, 130, 145, 160, 175, 190, 210, 230, 250, 275, 300, 330, 360, 400, 440, 490, 540,
            600, 660, 730, 800, 880, 960, 1050, 1150, 1260, 1380, 1510, 1650, 1800, 1960, 2130, 2310, 2500, 2700, 2920, 3160,
            3420, 3700, 4000, 4350, 4750, 5200, 5700, 6300, 7000, 7800, 8700, 9700, 10800, 12000, 13300, 14700, 16200, 17800, 19500, 21300,
            23200, 25200, 27400, 29800, 32400, 35200, 38200, 41400, 44800, 48400, 52200, 56200, 60400, 64800, 69400, 74200, 79200, 84700, 90700, 97200,
            104200, 111700, 119700, 128200, 137200, 146700, 156700, 167700, 179700, 192700, 206700, 221700, 237700, 254700, 272700, 291700, 311700, 333700, 357700, 383700
    };

    private static final double[] UNCOMMON = {
            0, 175, 190, 210, 230, 250, 275, 300, 330, 360, 400, 440, 490, 540, 600, 660, 730, 800, 880, 960,
            1050, 1150, 1260, 1380, 1510, 1650, 1800, 1960, 2130, 2310, 2500, 2700, 2920, 3160, 3420, 3700, 4000, 4350, 4750, 5200,
            5700, 6300, 7000, 7800, 8700, 9700, 10800, 12000, 13300, 14700, 16200, 17800, 19500, 21300, 23200, 25200, 27400, 29800, 32400, 35200,
            38200, 41400, 44800, 48400, 52200, 56200, 60400, 64800, 69400, 74200, 79200, 84700, 90700, 97200, 104200, 111700, 119700, 128200, 137200, 146700,
            156700, 167700, 179700, 192700, 206700, 221700, 237700, 254700, 272700, 291700, 311700, 333700, 357700, 383700, 411700, 441700, 476700, 516700, 561700, 611700
    };

    private static final double[] RARE = {
            0, 275, 300, 330, 360, 400, 440, 490, 540, 600, 660, 730, 800, 880, 960, 1050, 1150, 1260, 1380, 1510,
            1650, 1800, 1960, 2130, 2310, 2500, 2700, 2920, 3160, 3420, 3700, 4000, 4350, 4750, 5200, 5700, 6300, 7000, 7800, 8700,
            9700, 10800, 12000, 13300, 14700, 16200, 17800, 19500, 21300, 23200, 25200, 27400, 29800, 32400, 35200, 38200, 41400, 44800, 48400, 52200,
            56200, 60400, 64800, 69400, 74200, 79200, 84700, 90700, 97200, 104200, 111700, 119700, 128200, 137200, 146700, 156700, 167700, 179700, 192700, 206700,
            221700, 237700, 254700, 272700, 291700, 311700, 333700, 357700, 383700, 411700, 441700, 476700, 516700, 561700, 611700, 666700, 726700, 791700, 861700, 936700
    };

    private static final double[] EPIC = {
            0, 440, 490, 540, 600, 660, 730, 800, 880, 960, 1050, 1150, 1260, 1380, 1510, 1650, 1800, 1960, 2130, 2310,
            2500, 2700, 2920, 3160, 3420, 3700, 4000, 4350, 4750, 5200, 5700, 6300, 7000, 7800, 8700, 9700, 10800, 12000, 13300, 14700,
            16200, 17800, 19500, 21300, 23200, 25200, 27400, 29800, 32400, 35200, 38200, 41400, 44800, 48400, 52200, 56200, 60400, 64800, 69400, 74200,
            79200, 84700, 90700, 97200, 104200, 111700, 119700, 128200, 137200, 146700, 156700, 167700, 179700, 192700, 206700, 221700, 237700, 254700, 272700, 291700,
            311700, 333700, 357700, 383700, 411700, 441700, 476700, 516700, 561700, 611700, 666700, 726700, 791700, 861700, 936700, 1016700, 1101700, 1191700, 1286700, 1386700
    };

    private static final double[] LEGENDARY = {
            0, 660, 730, 800, 880, 960, 1050, 1150, 1260, 1380, 1510, 1650, 1800, 1960, 2130, 2310, 2500, 2700, 2920, 3160,
            3420, 3700, 4000, 4350, 4750, 5200, 5700, 6300, 7000, 7800, 8700, 9700, 10800, 12000, 13300, 14700, 16200, 17800, 19500, 21300,
            23200, 25200, 27400, 29800, 32400, 35200, 38200, 41400, 44800, 48400, 52200, 56200, 60400, 64800, 69400, 74200, 79200, 84700, 90700, 97200,
            104200, 111700, 119700, 128200, 137200, 146700, 156700, 167700, 179700, 192700, 206700, 221700, 237700, 254700, 272700, 291700, 311700, 333700, 357700, 383700,
            411700, 441700, 476700, 516700, 561700, 611700, 666700, 726700, 791700, 861700, 936700, 1016700, 1101700, 1191700, 1286700, 1386700, 1496700, 1616700, 1746700, 1886700
    };

    /** Cumulative XP required to reach level {@code l} (index = level, 1..100). */
    private static final double[][] CUMULATIVE = new double[5][201];

    static {
        double[][] tables = {COMMON, UNCOMMON, RARE, EPIC, LEGENDARY};
        for (int r = 0; r < tables.length; r++) {
            double[] raw = tables[r];
            CUMULATIVE[r][1] = 0;
            for (int level = 2; level <= 100; level++) {
                CUMULATIVE[r][level] = CUMULATIVE[r][level - 1] + raw[level - 1];
            }
            // Golden Dragon (Legendary table) extends to level 200 at a flat 1,886,700 XP per level.
            for (int level = 101; level <= 200; level++) {
                CUMULATIVE[r][level] = CUMULATIVE[r][level - 1] + GOLDEN_DRAGON_LEVEL_XP;
            }
        }
    }

    private PetXpTable() {
    }

    private static int tableIndex(Rarity rarity) {
        if (rarity == null) return 4;
        return switch (rarity) {
            case COMMON -> 0;
            case UNCOMMON -> 1;
            case RARE -> 2;
            case EPIC -> 3;
            default -> 4; // LEGENDARY, MYTHIC
        };
    }

    /** Level (1..maxLevel) reached with the given total pet XP. */
    public static int levelFor(PetType type, Rarity rarity, double xp) {
        int maxLevel = type.getMaxLevel();
        double[] cum = CUMULATIVE[tableIndex(rarity)];
        int level = 1;
        for (int l = 2; l <= maxLevel; l++) {
            if (xp >= cum[l]) {
                level = l;
            } else {
                break;
            }
        }
        return level;
    }

    /** Total XP required to be exactly at {@code level} (clamped to 1..maxLevel). */
    public static double totalXpForLevel(PetType type, Rarity rarity, int level) {
        int clamped = Math.max(1, Math.min(type.getMaxLevel(), level));
        return CUMULATIVE[tableIndex(rarity)][clamped];
    }

    /** Total XP required to reach the pet's maximum level. */
    public static double maxXp(PetType type, Rarity rarity) {
        return totalXpForLevel(type, rarity, type.getMaxLevel());
    }

    /** XP needed to go from {@code level} to {@code level + 1}; 0 at max level. */
    public static double xpToNext(PetType type, Rarity rarity, int level) {
        if (level < 1 || level >= type.getMaxLevel()) return 0.0;
        double[] cum = CUMULATIVE[tableIndex(rarity)];
        if (level >= 200) return 0.0;
        return cum[level + 1] - cum[level];
    }

    /** Progress (0..1) from the current level towards the next one. */
    public static double progress(PetType type, Rarity rarity, double xp) {
        int level = levelFor(type, rarity, xp);
        if (level >= type.getMaxLevel()) return 1.0;
        double[] cum = CUMULATIVE[tableIndex(rarity)];
        double start = cum[level];
        double end = cum[level + 1];
        if (end <= start) return 1.0;
        double p = (xp - start) / (end - start);
        return Math.max(0.0, Math.min(1.0, p));
    }

    /** XP already earned inside the current level. */
    public static double xpIntoLevel(PetType type, Rarity rarity, double xp) {
        int level = levelFor(type, rarity, xp);
        return Math.max(0.0, xp - CUMULATIVE[tableIndex(rarity)][level]);
    }

    /** XP required to finish the current level (0 at max level). */
    public static double xpForNext(PetType type, Rarity rarity, double xp) {
        int level = levelFor(type, rarity, xp);
        return xpToNext(type, rarity, level);
    }
}
