package fun.ascent.skyblock.enchantment;

import fun.ascent.skyblock.enchantment.impl.*;
import fun.ascent.skyblock.item.ItemType;
import lombok.Getter;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Getter
public enum EnchantmentRegistry {
    SHARPNESS("Sharpness", new SharpnessEnchantment()),
    CRITICAL("Critical", new CriticalEnchantment()),
    LIFE_STEAL("Life Steal", new LifeStealEnchantment()),
    FIRST_STRIKE("First Strike", new FirstStrikeEnchantment()),
    SCAVENGER("Scavenger", new ScavengerEnchantment()),
    GROWTH("Growth", new GrowthEnchantment()),
    PROTECTION("Protection", new ProtectionEnchantment()),
    FORTUNE("Fortune", new FortuneEnchantment()),
    EFFICIENCY("Efficiency", new EfficiencyEnchantment()),
    GIANT_KILLER("Giant Killer", new GiantKillerEnchantment()),
    EXECUTE("Execute", new ExecuteEnchantment()),
    PROSECUTE("Prosecute", new ProsecuteEnchantment()),
    LETHALITY("Lethality", new LethalityEnchantment()),
    SMITE("Smite", new SmiteEnchantment()),
    ENDER_SLAYER("Ender Slayer", new EnderSlayerEnchantment()),
    CUBISM("Cubism", new CubismEnchantment()),
    SYPHON("Syphon", new SyphonEnchantment()),
    VAMPIRISM("Vampirism", new VampirismEnchantment()),
    TRIPLE_STRIKE("Triple-Strike", new TripleStrikeEnchantment()),
    THUNDERLORD("Thunderlord", new ThunderlordEnchantment()),
    CLEAVE("Cleave", new CleaveEnchantment()),
    BANE_OF_ARTHROPODS("Bane of Arthropods", new BaneOfArthropodsEnchantment()),
    IMPALING("Impaling", new ImpalingEnchantment()),
    FIRE_ASPECT("Fire Aspect", new FireAspectEnchantment()),
    KNOCKBACK("Knockback", new KnockbackEnchantment()),
    EXPERIENCE("Experience", new ExperienceEnchantment()),
    LOOTING("Looting", new LootingEnchantment()),
    TELEKINESIS("Telekinesis", new TelekinesisEnchantment()),
    SMELTING_TOUCH("Smelting Touch", new SmeltingTouchEnchantment()),
    SILK_TOUCH("Silk Touch", new SilkTouchEnchantment()),
    REJUVENATE("Rejuvenate", new RejuvenateEnchantment()),
    TRUE_PROTECTION("True Protection", new TrueProtectionEnchantment()),
    SUGAR_RUSH("Sugar Rush", new SugarRushEnchantment()),
    BIG_BRAIN("Big Brain", new BigBrainEnchantment()),

    // ── Expanded vanilla / table enchants ─────────────────────────────
    FEATHER_FALLING("Feather Falling", SimpleEnchantment.table(
            level -> "Reduces fall damage by " + (level * 10) + "%.",
            0, EnchantmentCategory.ARMOR)),
    POWER("Power", new SimpleEnchantment(
            level -> "Increases bow damage by " + new int[]{8, 16, 24, 32, 40, 50, 65}[Math.max(0, Math.min(6, level - 1))] + "%.",
            Map.of(1, 10, 2, 15, 3, 20, 4, 25, 5, 30), 0, true, 5, EnchantmentCategory.BOW)),
    INFINITE_QUIVER("Infinite Quiver", new SimpleEnchantment(
            level -> "Grants a " + (level * 10) + "% chance to not consume arrows.",
            Map.of(1, 10, 2, 15, 3, 20, 4, 25, 5, 30), 0, true, 5, EnchantmentCategory.BOW)),
    OVERLOAD("Overload", new SimpleEnchantment(
            level -> "Increases bow damage by " + (level * 5) + "% and Crit Chance by " + (level * 2) + "%.",
            Map.of(1, 15, 2, 25, 3, 35, 4, 50, 5, 75), 0, true, 5, EnchantmentCategory.BOW)),

    // ── Ultimate enchants (book-only, never listed in the Enchantment Table) ──
    ULTIMATE_WISE("Ultimate Wise", SimpleEnchantment.ultimate(
            level -> "Reduces the Mana cost of all abilities by " + (level * 10) + "%.",
            5, EnchantmentCategory.SWORD, EnchantmentCategory.ARMOR, EnchantmentCategory.TOOL,
            EnchantmentCategory.BOW, EnchantmentCategory.FISHING_ROD)),
    WISDOM("Wisdom", SimpleEnchantment.ultimate(
            level -> "Grants +" + (level * 100) + " Intelligence.", 5, EnchantmentCategory.ARMOR)),
    LAST_STAND("Last Stand", SimpleEnchantment.ultimate(
            level -> "When at or below 40% Health, gain +" + (level * 10) + "% Defense.", 5, EnchantmentCategory.ARMOR)),
    LEGION("Legion", SimpleEnchantment.ultimate(
            level -> "Increases all stats by " + (level * 0.07) + "% per nearby player within 7 blocks.", 5, EnchantmentCategory.ARMOR)),
    SOUL_EATER("Soul Eater", SimpleEnchantment.ultimate(
            level -> "On kill, gain +" + (level * 2) + " Strength for 60s.", 5, EnchantmentCategory.SWORD)),
    SWARM("Swarm", SimpleEnchantment.ultimate(
            level -> "Increases damage dealt by " + (level * 5) + "% for each nearby mob within 2 blocks.", 5, EnchantmentCategory.SWORD)),
    COMBO("Combo", SimpleEnchantment.ultimate(
            level -> "Increases damage dealt by " + (level * 2) + "% for each consecutive kill within 4s.", 5, EnchantmentCategory.SWORD)),
    ULTIMATE_JERRY("Ultimate Jerry", SimpleEnchantment.ultimate(
            level -> "Adds +" + (level * 10) + " Strength and Damage to Aspect of the Jerry.", 5, EnchantmentCategory.SWORD)),
    BANK("Bank", new SimpleEnchantment(
            level -> "Saves " + (level * 10) + "% of your coins on death.", Map.of(1, 10, 2, 15, 3, 20, 4, 25, 5, 30),
            0, false, 0, EnchantmentCategory.ARMOR)),
    NO_PAIN_NO_GAIN("No Pain No Gain", new SimpleEnchantment(
            level -> "Gain +" + (level * 10) + " Defense for 5s after taking damage.",
            Map.of(1, 10, 2, 20, 3, 30, 4, 40, 5, 50), 0, false, 0, EnchantmentCategory.ARMOR)),
    CHAMPION("Champion", new SimpleEnchantment(
            level -> "Grants +" + (level * 10) + "% Combat XP from mobs.",
            Map.of(1, 10, 2, 15, 3, 20, 4, 25, 5, 30), 0, false, 0, EnchantmentCategory.SWORD)),
    EXPERTISE("Expertise", new SimpleEnchantment(
            level -> "Grants +" + (level * 5) + "% Fishing XP.", Map.of(1, 10, 2, 15, 3, 20, 4, 25, 5, 30),
            0, false, 0, EnchantmentCategory.FISHING_ROD)),
    TOXOPHILITE("Toxophilite", new SimpleEnchantment(
            level -> "Increases arrow damage by " + (level * 8) + "% against distant targets.",
            Map.of(1, 10, 2, 15, 3, 20, 4, 25, 5, 30), 0, true, 5, EnchantmentCategory.BOW)),
    REND("Rend", SimpleEnchantment.ultimate(
            level -> "Arrows stack Rend on enemies, dealing damage when triggered.", 5, EnchantmentCategory.BOW));

    private static final Map<String, Set<String>> CONFLICTS = Map.ofEntries(
            Map.entry("FIRST_STRIKE", Set.of("TRIPLE_STRIKE")),
            Map.entry("TRIPLE_STRIKE", Set.of("FIRST_STRIKE")),
            Map.entry("EXECUTE", Set.of("PROSECUTE")),
            Map.entry("PROSECUTE", Set.of("EXECUTE")),
            Map.entry("GIANT_KILLER", Set.of("TITAN_KILLER")),
            Map.entry("PROTECTION", Set.of("BLAST_PROTECTION", "FIRE_PROTECTION", "PROJECTILE_PROTECTION")),
            Map.entry("BLAST_PROTECTION", Set.of("PROTECTION", "FIRE_PROTECTION", "PROJECTILE_PROTECTION")),
            Map.entry("FIRE_PROTECTION", Set.of("PROTECTION", "BLAST_PROTECTION", "PROJECTILE_PROTECTION")),
            Map.entry("PROJECTILE_PROTECTION", Set.of("PROTECTION", "BLAST_PROTECTION", "FIRE_PROTECTION"))
    );

    private final String displayName;
    private final Enchantment enchantment;

    EnchantmentRegistry(String displayName, Enchantment enchantment) {
        this.displayName = displayName;
        this.enchantment = enchantment;
    }

    public String getKey() {
        return displayName.toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
    }

    public static List<EnchantmentRegistry> forItemType(ItemType type) {
        List<EnchantmentCategory> categories = EnchantmentCategory.forItemType(type);
        return Arrays.stream(values())
                .filter(reg -> reg.enchantment.getCategories().stream().anyMatch(categories::contains))
                .toList();
    }

    public static EnchantmentRegistry fromKey(String key) {
        if (key == null) return null;
        String normalized = key.toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        for (EnchantmentRegistry reg : values()) {
            if (reg.getKey().equals(normalized) || reg.name().equalsIgnoreCase(key)) return reg;
        }
        return null;
    }

    public static EnchantmentRegistry fromDisplayName(String name) {
        if (name == null) return null;
        for (EnchantmentRegistry reg : values()) {
            if (reg.displayName.equalsIgnoreCase(name)) return reg;
        }
        return fromKey(name);
    }

    /** Enchantments mutually exclusive with {@code registry}. */
    public static Set<EnchantmentRegistry> conflictsFor(EnchantmentRegistry registry) {
        if (registry == null) return Set.of();
        Set<String> names = CONFLICTS.get(registry.name());
        if (names == null || names.isEmpty()) return Set.of();
        Set<EnchantmentRegistry> result = new LinkedHashSet<>();
        for (String name : names) {
            try {
                result.add(valueOf(name));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return result;
    }
}
