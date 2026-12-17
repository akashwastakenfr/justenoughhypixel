package fun.ascent.skyblock.menus.command.blockGui;

import fun.ascent.skyblock.enchantment.EnchantmentRegistry;

/** Hypixel-style enchanting table costs and bookshelf-power rules. */
final class EnchantingCosts {

    static final int MAX_BOOKSHELF_POWER = 60;
    static final int RENAME_XP_COST = 1;

    private EnchantingCosts() {}

    static int clampBookshelfPower(int power) {
        return Math.max(0, Math.min(MAX_BOOKSHELF_POWER, power));
    }

    static int bookshelfRequirement(EnchantmentRegistry registry) {
        if (registry == null) return 0;
        return clampBookshelfPower(registry.getEnchantment().getBookshelfRequirement());
    }

    static boolean isTableObtainable(EnchantmentRegistry registry) {
        if (registry == null) return false;
        return registry.getEnchantment().isTableObtainable();
    }

    static int tableMaxLevel(EnchantmentRegistry registry) {
        if (registry == null) return 0;
        if (registry == EnchantmentRegistry.FIRST_STRIKE) return 4;
        return registry.getEnchantment().getMaxTableLevel();
    }

    /** XP level cost for the enchanting table, or -1 if that level is not offered. */
    static int xpCost(EnchantmentRegistry registry, int level) {
        if (registry == null || level <= 0) return -1;
        if (registry == EnchantmentRegistry.FIRST_STRIKE) {
            return switch (level) {
                case 1 -> 20;
                case 2 -> 30;
                case 3 -> 40;
                case 4 -> 75;
                default -> -1;
            };
        }
        int cost = registry.getEnchantment().getLevelCosts().getOrDefault(level, -1);
        return cost > 0 ? cost : -1;
    }

    /** Vanilla-like lapis cost per enchant tier: I-II = 1, III-IV = 2, V+ = 3. */
    static int lapisCost(int level) {
        return Math.max(1, Math.min(3, (Math.max(1, level) + 1) / 2));
    }
}
