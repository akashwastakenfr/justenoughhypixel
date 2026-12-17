package fun.ascent.skyblock.accessories;

import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.entity.Player;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registry of implemented Hypixel accessories with their exact rarities,
 * Accessory Power, stats and special effects (see the Hypixel SkyBlock Wiki).
 */
public final class AccessoryRegistry {

    private static final Map<String, Accessory> ACCESSORIES = new LinkedHashMap<>();

    private AccessoryRegistry() {
    }

    static {
        // ── Zombie line: reduces damage taken from Undead mobs ──────────────
        register(accessory("ZOMBIE_TALISMAN", "Zombie Talisman", Material.ROTTEN_FLESH, Rarity.COMMON,
                "zombie", 1, 3, 50, Map.of(), AccessoryEffect.UNDEAD_DAMAGE_REDUCTION, 5,
                "Take <white>5% <gray>less damage from <white>Undead <gray>mobs."));
        register(accessory("ZOMBIE_RING", "Zombie Ring", Material.ZOMBIE_HEAD, Rarity.UNCOMMON,
                "zombie", 2, 5, 500, Map.of(), AccessoryEffect.UNDEAD_DAMAGE_REDUCTION, 10,
                "Take <white>10% <gray>less damage from <white>Undead <gray>mobs."));
        register(accessory("ZOMBIE_ARTIFACT", "Zombie Artifact", Material.ZOMBIE_HEAD, Rarity.RARE,
                "zombie", 3, 8, 2500, Map.of(), AccessoryEffect.UNDEAD_DAMAGE_REDUCTION, 15,
                "Take <white>15% <gray>less damage from <white>Undead <gray>mobs."));

        // ── Speed line ──────────────────────────────────────────────────────
        register(accessory("SPEED_TALISMAN", "Speed Talisman", Material.SUGAR, Rarity.COMMON,
                "speed", 1, 3, 110, Map.of(Stats.SPEED, 1.0), AccessoryEffect.NONE, 0));
        register(accessory("SPEED_RING", "Speed Ring", Material.SUGAR, Rarity.UNCOMMON,
                "speed", 2, 5, 18_000, Map.of(Stats.SPEED, 3.0), AccessoryEffect.NONE, 0));
        register(accessory("SPEED_ARTIFACT", "Speed Artifact", Material.SUGAR_CANE, Rarity.RARE,
                "speed", 3, 8, 1_400_000, Map.of(Stats.SPEED, 5.0), AccessoryEffect.NONE, 0));

        // ── Intimidation line: low level mobs ignore the player ─────────────
        register(accessory("INTIMIDATION_TALISMAN", "Intimidation Talisman", Material.IRON_SWORD, Rarity.COMMON,
                "intimidation", 1, 3, 200, Map.of(), AccessoryEffect.INTIMIDATION, 1,
                "Level <white>1 <gray>mobs will no longer target you."));
        register(accessory("INTIMIDATION_RING", "Intimidation Ring", Material.GOLDEN_SWORD, Rarity.UNCOMMON,
                "intimidation", 2, 5, 0, Map.of(), AccessoryEffect.INTIMIDATION, 5,
                "Mobs at or below Level <white>5 <gray>will no longer target you."));
        register(accessory("INTIMIDATION_ARTIFACT", "Intimidation Artifact", Material.DIAMOND_SWORD, Rarity.RARE,
                "intimidation", 3, 8, 0, Map.of(), AccessoryEffect.INTIMIDATION, 25,
                "Mobs at or below Level <white>25 <gray>will no longer target you."));

        // ── Healing line: Vitality ──────────────────────────────────────────
        register(accessory("HEALING_TALISMAN", "Healing Talisman", Material.GHAST_TEAR, Rarity.COMMON,
                "healing", 1, 3, 0, Map.of(Stats.VITALITY, 2.0), AccessoryEffect.NONE, 0));
        register(accessory("HEALING_RING", "Healing Ring", Material.GHAST_TEAR, Rarity.UNCOMMON,
                "healing", 2, 5, 0, Map.of(Stats.VITALITY, 4.0), AccessoryEffect.NONE, 0));

        // ── Standalone elemental / utility accessories ──────────────────────
        register(accessory("FIRE_TALISMAN", "Fire Talisman", Material.BLAZE_POWDER, Rarity.COMMON,
                "fire", 1, 3, 0, Map.of(), AccessoryEffect.FIRE_IMMUNITY, 0,
                "Provides immunity against damage from <red>Fire<gray>."));
        register(accessory("LAVA_TALISMAN", "Lava Talisman", Material.MAGMA_CREAM, Rarity.UNCOMMON,
                "lava", 1, 5, 0, Map.of(), AccessoryEffect.LAVA_IMMUNITY, 0,
                "Provides immunity against damage from most <red>Lava<gray>."));
        register(accessory("NIGHT_VISION_CHARM", "Night Vision Charm", Material.ENDER_EYE, Rarity.COMMON,
                "night_vision", 1, 3, 2_500, Map.of(), AccessoryEffect.NIGHT_VISION, 0,
                "Grants permanent <blue>Night Vision I<gray>."));
        register(accessory("BAT_PERSON_TALISMAN", "Bat Person Talisman", Material.BAT_SPAWN_EGG, Rarity.COMMON,
                "bat_person", 1, 3, 0, Map.of(), AccessoryEffect.BAT_PERSON, 2,
                "Gain <white>+2 Defense<gray>, <white>Strength<gray>, and <white>Intelligence <gray>for each bat you have summoned."));
    }

    private static Accessory accessory(String id, String name, Material material, Rarity rarity,
                                       String family, int familyTier, int ap, double npcSellPrice,
                                       Map<Stats, Double> stats, AccessoryEffect effect, double effectValue,
                                       String... effectLore) {
        List<String> lore = new ArrayList<>();
        lore.add("Accessory Power: <white>+" + ap);
        if (effectLore != null && effectLore.length > 0) {
            lore.add("");
            Collections.addAll(lore, effectLore);
        }
        lore.add("");
        lore.add("<gray>Works while in Accessory Bag!");
        return new Accessory(id, name, material, rarity, family, familyTier, ap, npcSellPrice, stats, lore,
                effect, effectValue);
    }

    private static void register(Accessory accessory) {
        ACCESSORIES.put(accessory.itemId(), accessory);
    }

    public static Accessory get(String id) {
        if (id == null) return null;
        return ACCESSORIES.get(id.toUpperCase(Locale.ROOT));
    }

    public static boolean isAccessory(String id) {
        return get(id) != null;
    }

    public static Collection<Accessory> getAll() {
        return Collections.unmodifiableCollection(ACCESSORIES.values());
    }

    public static List<String> ids() {
        return List.copyOf(ACCESSORIES.keySet());
    }

    /** Accessory Power granted by a rarity (matches the Hypixel Wiki table). */
    public static int accessoryPowerFor(Rarity rarity) {
        if (rarity == null) return 0;
        return switch (rarity) {
            case COMMON, SPECIAL -> 3;
            case UNCOMMON, VERY_SPECIAL -> 5;
            case RARE -> 8;
            case EPIC -> 12;
            case LEGENDARY -> 16;
            case MYTHIC, ADMIN -> 22;
            case DIVINE -> 28;
            case ULTIMATE -> 1;
        };
    }

    /** Builds a canonical SkyblockItem directly from the accessory metadata. */
    public static SkyblockItem buildSkyblockItem(String id) {
        Accessory accessory = get(id);
        if (accessory == null) return null;
        SkyblockItem.Builder builder = SkyblockItem.builder(accessory.itemId(), accessory.material(), accessory.rarity())
                .displayName(accessory.displayName())
                .itemType(ItemType.ACCESSORY)
                .npcSellPrice(accessory.npcSellPrice())
                .enchantable(false)
                .reforgeable(false)
                .unstackable(true);
        for (Map.Entry<Stats, Double> entry : accessory.stats().entrySet()) {
            builder.stat(entry.getKey(), entry.getValue());
        }
        if (!accessory.lore().isEmpty()) {
            builder.description(accessory.lore().toArray(new String[0]));
        }
        return builder.build();
    }

    public static ItemStack buildItemStack(String id) {
        return buildItemStack(id, null);
    }

    public static ItemStack buildItemStack(String id, Player player) {
        SkyblockItem item = buildSkyblockItem(id);
        return item == null ? ItemStack.AIR : item.buildItemStack(player);
    }
}
