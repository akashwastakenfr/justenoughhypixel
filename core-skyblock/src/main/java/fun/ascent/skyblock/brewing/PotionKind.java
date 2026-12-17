package fun.ascent.skyblock.brewing;

import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Brewable potion families (Hypixel SkyBlock Alchemy core).
 * WATER / AWKWARD are base potions; every other kind is an effect potion
 * brewed from an Awkward Potion and {@link #getIngredient()}.
 */
public enum PotionKind {

    WATER("water", "Water Bottle", null, 0x3F76E4),
    AWKWARD("awkward", "Awkward Potion", null, 0x5A5AB0),

    SPEED("speed", "Speed", Material.SUGAR, 0x33EBFF),
    STRENGTH("strength", "Strength", Material.BLAZE_POWDER, 0x932423),
    CRITICAL("critical", "Critical", Material.SPIDER_EYE, 0xB00000),
    ARCHERY("archery", "Archery", Material.FEATHER, 0xD0A040),
    REGENERATION("regeneration", "Regeneration", Material.GHAST_TEAR, 0xCD5CAB),
    HEALING("healing", "Healing", Material.GLISTERING_MELON_SLICE, 0xF82423),
    MANA("mana", "Mana", Material.LAPIS_LAZULI, 0x2A6BFF),
    RESISTANCE("resistance", "Resistance", Material.TURTLE_HELMET, 0x4E9E7B),
    FIRE_RESISTANCE("fire_resistance", "Fire Resistance", Material.MAGMA_CREAM, 0xE49A3A),
    NIGHT_VISION("night_vision", "Night Vision", Material.GOLDEN_CARROT, 0x1F1FA1),
    WATER_BREATHING("water_breathing", "Water Breathing", Material.PUFFERFISH, 0x2E5299),
    STAMINA("stamina", "Stamina", Material.RABBIT_FOOT, 0x7CAFC6);

    public record VanillaEffect(String key, int amplifier, int durationTicks) {}

    private final String id;
    private final String displayName;
    private final Material ingredient;
    private final int colorRgb;

    PotionKind(String id, String displayName, Material ingredient, int colorRgb) {
        this.id = id;
        this.displayName = displayName;
        this.ingredient = ingredient;
        this.colorRgb = colorRgb;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public Material getIngredient() { return ingredient; }
    public int getColorRgb() { return colorRgb; }

    public boolean isEffect() {
        return this != WATER && this != AWKWARD;
    }

    public boolean isInstant() {
        return this == HEALING;
    }

    /** Flat stat bonuses granted by this potion at the given level (1 or 2). */
    public Map<Stats, Double> statBonuses(int level) {
        Map<Stats, Double> map = new EnumMap<>(Stats.class);
        int lvl = Math.max(1, Math.min(2, level));
        switch (this) {
            case SPEED -> map.put(Stats.SPEED, 5.0 * lvl);
            case STRENGTH -> map.put(Stats.STRENGTH, 5.0 * lvl);
            case CRITICAL -> {
                map.put(Stats.CRITICAL_CHANCE, 5.0 * lvl);
                map.put(Stats.CRITICAL_DAMAGE, 10.0 * lvl);
            }
            case ARCHERY -> map.put(Stats.BONUS_DAMAGE, 12.0 * lvl);
            case REGENERATION -> map.put(Stats.HEALTH_REGEN, 2.5 * lvl);
            case MANA -> map.put(Stats.INTELLIGENCE, 10.0 * lvl);
            case RESISTANCE -> map.put(Stats.DEFENSE, 10.0 * lvl);
            case STAMINA -> map.put(Stats.SPEED, 5.0 * lvl);
            default -> {}
        }
        return map;
    }

    /** Vanilla mob effects paired with the SkyBlock stat bonuses. */
    public List<VanillaEffect> vanillaEffects(int level, int durationSeconds) {
        int lvl = Math.max(1, Math.min(2, level));
        int amp = lvl - 1;
        int ticks = this == HEALING ? 1 : Math.max(20, durationSeconds * 20);
        List<VanillaEffect> list = new ArrayList<>();
        switch (this) {
            case REGENERATION -> list.add(new VanillaEffect("regeneration", amp, ticks));
            case RESISTANCE -> list.add(new VanillaEffect("resistance", amp, ticks));
            case FIRE_RESISTANCE -> list.add(new VanillaEffect("fire_resistance", 0, ticks));
            case NIGHT_VISION -> list.add(new VanillaEffect("night_vision", 0, ticks));
            case WATER_BREATHING -> list.add(new VanillaEffect("water_breathing", 0, ticks));
            case HEALING -> list.add(new VanillaEffect("instant_health", amp, 1));
            case STAMINA -> list.add(new VanillaEffect("jump_boost", amp, ticks));
            default -> {}
        }
        return list;
    }

    /** Human-readable bonus lines used in potion lore. */
    public List<String> effectLore(int level) {
        int lvl = Math.max(1, Math.min(2, level));
        List<String> lines = new ArrayList<>();
        switch (this) {
            case SPEED -> lines.add("<gray>+<white>" + fmt(5 * lvl) + " Speed");
            case STRENGTH -> lines.add("<gray>+<red>" + fmt(5 * lvl) + " Strength");
            case CRITICAL -> {
                lines.add("<gray>+<blue>" + fmt(5 * lvl) + "% Crit Chance");
                lines.add("<gray>+<blue>" + fmt(10 * lvl) + "% Crit Damage");
            }
            case ARCHERY -> lines.add("<gray>+<gold>" + fmt(12 * lvl) + "% Bonus Damage");
            case REGENERATION -> {
                lines.add("<gray>+<red>" + fmt(2.5 * lvl) + " Health Regen");
                lines.add("<gray>Regeneration " + roman(lvl));
            }
            case HEALING -> lines.add("<gray>Restores <red>" + fmt(20 * lvl) + " Health");
            case MANA -> {
                lines.add("<gray>+<aqua>" + fmt(10 * lvl) + " Intelligence");
                lines.add("<gray>Restores <aqua>" + fmt(50 * lvl) + " Mana");
            }
            case RESISTANCE -> {
                lines.add("<gray>+<green>" + fmt(10 * lvl) + " Defense");
                lines.add("<gray>Resistance " + roman(lvl));
            }
            case FIRE_RESISTANCE -> lines.add("<gray>Fire Resistance");
            case NIGHT_VISION -> lines.add("<gray>Night Vision");
            case WATER_BREATHING -> lines.add("<gray>Water Breathing");
            case STAMINA -> {
                lines.add("<gray>+<white>" + fmt(5 * lvl) + " Speed");
                lines.add("<gray>Jump Boost " + roman(lvl));
            }
            default -> {}
        }
        return lines;
    }

    public static String roman(int level) {
        return level >= 2 ? "II" : "I";
    }

    private static String fmt(double value) {
        return value == Math.floor(value) ? String.valueOf((int) value) : String.valueOf(value);
    }

    /** Resolve an ingredient material to an effect potion family (Awkward + ingredient). */
    public static PotionKind fromIngredient(Material material) {
        if (material == null) return null;
        for (PotionKind kind : values()) {
            if (kind.ingredient != null && kind.ingredient == material) return kind;
        }
        return null;
    }

    public static PotionKind fromId(String id) {
        if (id == null) return null;
        String norm = id.toLowerCase(java.util.Locale.ROOT).trim();
        switch (norm) {
            case "swiftness", "speed_potion" -> norm = "speed";
            case "crit", "critical_potion" -> norm = "critical";
            case "regen", "regeneration_potion" -> norm = "regeneration";
            case "heal", "healing_potion" -> norm = "healing";
            case "fireresistance", "fire_res", "fire_resistance_potion" -> norm = "fire_resistance";
            case "nightvision", "night_vision_potion" -> norm = "night_vision";
            case "waterbreathing", "water_breathing_potion" -> norm = "water_breathing";
            default -> {}
        }
        for (PotionKind kind : values()) {
            if (kind.id.equals(norm) || kind.name().equalsIgnoreCase(norm)) return kind;
        }
        return null;
    }
}
