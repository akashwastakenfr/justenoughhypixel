package fun.ascent.skyblock.enchantment;

import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.item.ItemStack;

/** Central helpers for enchantment effects that are shared by combat, stats and item use. */
public final class EnchantmentEffects {

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HELMET, EquipmentSlot.CHESTPLATE, EquipmentSlot.LEGGINGS, EquipmentSlot.BOOTS
    };
    private static final int[] GROWTH_HEALTH = {15, 30, 45, 60, 75, 90, 105, 120};

    private EnchantmentEffects() {}

    public static int armorLevel(SkyblockPlayer player, EnchantmentRegistry registry) {
        if (player == null || registry == null) return 0;
        int total = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = player.getEquipment(slot);
            if (piece == null || piece.isAir()) continue;
            total += Math.max(0, EnchantmentNBT.getEnchantmentLevel(piece, registry));
        }
        return total;
    }

    public static int heldLevel(SkyblockPlayer player, EnchantmentRegistry registry) {
        if (player == null || registry == null) return 0;
        ItemStack held = player.getEquipment(EquipmentSlot.MAIN_HAND);
        if (held == null || held.isAir()) return 0;
        return Math.max(0, EnchantmentNBT.getEnchantmentLevel(held, registry));
    }

    public static double growthHealth(int level) {
        if (level <= 0) return 0.0;
        return GROWTH_HEALTH[Math.min(level, GROWTH_HEALTH.length) - 1];
    }

    /** Ultimate Wise: 10% mana cost reduction per level, capped at 50%. */
    public static double ultimateWiseMultiplier(ItemStack stack) {
        int level = Math.max(0, EnchantmentNBT.getEnchantmentLevel(stack, EnchantmentRegistry.ULTIMATE_WISE));
        return 1.0 - Math.min(0.5, level * 0.10);
    }

    public static int ultimateWiseManaCost(ItemStack stack, int baseManaCost) {
        if (baseManaCost <= 0) return 0;
        return (int) Math.max(1, Math.round(baseManaCost * ultimateWiseMultiplier(stack)));
    }

    /** Bank: saves 10% of death-lost coins per armor level, up to 100%. */
    public static double bankSavePercent(SkyblockPlayer player) {
        int level = armorLevel(player, EnchantmentRegistry.BANK);
        return Math.min(1.0, level * 0.10);
    }

    /** Champion: +10% Combat XP per level on the held sword. */
    public static double combatXpMultiplier(SkyblockPlayer player) {
        int level = heldLevel(player, EnchantmentRegistry.CHAMPION);
        return 1.0 + Math.min(5, level) * 0.10;
    }

    public static double noPainNoGainDefense(SkyblockPlayer player) {
        return armorLevel(player, EnchantmentRegistry.NO_PAIN_NO_GAIN) * 10.0;
    }

    /** Prestige/enchanting skill XP granted by spending XP levels (wiki: 3.5 * X^1.5). */
    public static double enchantingXpForLevels(int xpLevelsSpent) {
        if (xpLevelsSpent <= 0) return 0.0;
        return 3.5 * Math.pow(xpLevelsSpent, 1.5);
    }
}
