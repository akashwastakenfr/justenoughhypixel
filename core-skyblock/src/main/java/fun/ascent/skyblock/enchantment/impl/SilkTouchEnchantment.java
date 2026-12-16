package fun.ascent.skyblock.enchantment.impl;

import fun.ascent.skyblock.enchantment.Enchantment;
import fun.ascent.skyblock.enchantment.EnchantmentCategory;
import java.util.List;
import java.util.Map;

public final class SilkTouchEnchantment implements Enchantment {
    @Override
    public String getDescription(int level) {
        return "Mined blocks drop themselves instead of their usual drops.";
    }

    @Override
    public Map<Integer, Integer> getLevelCosts() {
        return Map.of(1, 10);
    }

    @Override
    public List<EnchantmentCategory> getCategories() {
        return List.of(EnchantmentCategory.TOOL);
    }

    @Override
    public int getBookshelfRequirement() {
        return 0;
    }
}
