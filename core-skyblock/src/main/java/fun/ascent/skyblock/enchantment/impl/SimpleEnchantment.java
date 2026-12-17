package fun.ascent.skyblock.enchantment.impl;

import fun.ascent.skyblock.enchantment.Enchantment;
import fun.ascent.skyblock.enchantment.EnchantmentCategory;

import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/** Data-driven enchantment used by the expanded registry (descriptions, costs, categories). */
public final class SimpleEnchantment implements Enchantment {

    private final IntFunction<String> description;
    private final Map<Integer, Integer> costs;
    private final List<EnchantmentCategory> categories;
    private final int bookshelfRequirement;
    private final boolean tableObtainable;
    private final int maxTableLevel;

    public SimpleEnchantment(IntFunction<String> description, Map<Integer, Integer> costs,
                             int bookshelfRequirement, boolean tableObtainable, int maxTableLevel,
                             EnchantmentCategory... categories) {
        this.description = description;
        this.costs = costs;
        this.categories = List.of(categories);
        this.bookshelfRequirement = bookshelfRequirement;
        this.tableObtainable = tableObtainable;
        this.maxTableLevel = maxTableLevel;
    }

    public static SimpleEnchantment table(IntFunction<String> description, int bookshelfRequirement,
                                          EnchantmentCategory... categories) {
        return new SimpleEnchantment(description, Map.of(1, 10, 2, 15, 3, 20, 4, 25, 5, 30),
                bookshelfRequirement, true, 5, categories);
    }

    public static SimpleEnchantment table5(IntFunction<String> description, int bookshelfRequirement,
                                           EnchantmentCategory... categories) {
        return new SimpleEnchantment(description, Map.of(1, 10, 2, 20, 3, 30, 4, 40, 5, 50),
                bookshelfRequirement, true, 5, categories);
    }

    public static SimpleEnchantment ultimate(IntFunction<String> description, int maxLevel,
                                             EnchantmentCategory... categories) {
        Map<Integer, Integer> costs = new java.util.LinkedHashMap<>();
        for (int level = 1; level <= maxLevel; level++) costs.put(level, 10 + (level - 1) * 10);
        return new SimpleEnchantment(description, costs, 0, false, 0, categories);
    }

    @Override
    public String getDescription(int level) {
        int clamped = Math.max(1, Math.min(getMaxLevel(), level));
        return description.apply(clamped);
    }

    @Override
    public Map<Integer, Integer> getLevelCosts() {
        return costs;
    }

    @Override
    public List<EnchantmentCategory> getCategories() {
        return categories;
    }

    @Override
    public int getBookshelfRequirement() {
        return bookshelfRequirement;
    }

    @Override
    public boolean isTableObtainable() {
        return tableObtainable;
    }

    @Override
    public int getMaxTableLevel() {
        return maxTableLevel <= 0 ? 0 : Math.min(maxTableLevel, getMaxLevel());
    }
}
