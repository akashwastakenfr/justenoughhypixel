package fun.ascent.skyblock.brewing;

import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Pure recipe resolver for the Brewing Stand (no server/player dependencies).
 *
 * Recipes:
 *   Water Bottle + Nether Wart -> Awkward Potion
 *   Awkward Potion + ingredient -> effect potion (level I, 3:00)
 *   effect potion + Redstone / Enchanted Redstone / Enchanted Redstone Lamp -> Long (8:00)
 *   effect potion + Glowstone Dust / Enchanted Glowstone Dust / Enchanted Glowstone -> level II (2:00)
 *   effect potion + Gunpowder or Dragon's Breath -> Splash variant (self-drink, lingering simplified)
 * Redstone and Glowstone are mutually exclusive; a potion can only be modified once per type.
 */
public final class BrewingRecipes {

    public static final long BREW_TIME_MS = 5_000L;
    public static final double ALCHEMY_XP_PER_POTION = 25.0;

    private static final Set<String> REDSTONE_IDS = Set.of("REDSTONE", "ENCHANTED_REDSTONE", "ENCHANTED_REDSTONE_LAMP");
    private static final Set<String> GLOWSTONE_IDS = Set.of("GLOWSTONE_DUST", "ENCHANTED_GLOWSTONE_DUST", "ENCHANTED_GLOWSTONE");
    private static final Set<String> SPLASH_IDS = Set.of("GUNPOWDER", "DRAGON_BREATH");

    private BrewingRecipes() {}

    public static PotionState resolve(PotionState input, Material material) {
        return resolve(input, material, null);
    }

    public static PotionState resolve(PotionState input, Material material, String ingredientItemId) {
        if (input == null || material == null) return null;
        String id = ingredientItemId == null ? null : ingredientItemId.toUpperCase(java.util.Locale.ROOT);

        if (input.kind() == PotionKind.WATER) {
            if (material == Material.NETHER_WART) return PotionState.awkward();
            return null;
        }

        if (input.kind() == PotionKind.AWKWARD) {
            PotionKind effect = PotionKind.fromIngredient(material);
            if (effect != null && effect.isEffect()) {
                return new PotionState(effect, 1, false, input.splash());
            }
            return null;
        }

        // Effect potion: modifiers only.
        if (isRedstoneCatalyst(material, id)) {
            if (input.extended() || input.level() >= 2) return null;
            return new PotionState(input.kind(), 1, true, input.splash());
        }
        if (isGlowstoneCatalyst(material, id)) {
            if (input.extended() || input.level() >= 2) return null;
            return new PotionState(input.kind(), 2, false, input.splash());
        }
        if (isSplashCatalyst(material, id)) {
            if (input.splash()) return null;
            return new PotionState(input.kind(), input.level(), input.extended(), true);
        }
        return null;
    }

    public static boolean isRedstoneCatalyst(Material material, String id) {
        if (material == Material.REDSTONE) return true;
        if (id == null) return false;
        return REDSTONE_IDS.contains(id.toUpperCase(java.util.Locale.ROOT));
    }

    public static boolean isGlowstoneCatalyst(Material material, String id) {
        if (material == Material.GLOWSTONE_DUST) return true;
        if (id == null) return false;
        return GLOWSTONE_IDS.contains(id.toUpperCase(java.util.Locale.ROOT));
    }

    public static boolean isSplashCatalyst(Material material, String id) {
        if (material == Material.GUNPOWDER || material == Material.DRAGON_BREATH) return true;
        if (id == null) return false;
        return SPLASH_IDS.contains(id.toUpperCase(java.util.Locale.ROOT));
    }

    public static boolean isFuel(Material material) {
        return material == Material.BLAZE_POWDER;
    }

    /** True if the ingredient could do something to at least one potion family. */
    public static boolean isKnownIngredient(Material material, String id) {
        if (material == null) return false;
        if (material == Material.NETHER_WART) return true;
        if (PotionKind.fromIngredient(material) != null) return true;
        return isRedstoneCatalyst(material, id) || isGlowstoneCatalyst(material, id) || isSplashCatalyst(material, id);
    }

    public static String ingredientName(Material material, String id) {
        if (material == null) return "None";
        if (id != null) {
            String upper = id.toUpperCase(java.util.Locale.ROOT);
            if (upper.equals("ENCHANTED_REDSTONE")) return "Enchanted Redstone";
            if (upper.equals("ENCHANTED_GLOWSTONE_DUST")) return "Enchanted Glowstone Dust";
            if (upper.equals("ENCHANTED_REDSTONE_LAMP")) return "Enchanted Redstone Lamp";
            if (upper.equals("ENCHANTED_GLOWSTONE")) return "Enchanted Glowstone";
        }
        return switch (material) {
            case NETHER_WART -> "Nether Wart";
            case BLAZE_POWDER -> "Blaze Powder";
            case SUGAR -> "Sugar";
            case SPIDER_EYE -> "Spider Eye";
            case FEATHER -> "Feather";
            case GHAST_TEAR -> "Ghast Tear";
            case GLISTERING_MELON_SLICE -> "Glistering Melon Slice";
            case LAPIS_LAZULI -> "Lapis Lazuli";
            case TURTLE_HELMET -> "Turtle Shell";
            case MAGMA_CREAM -> "Magma Cream";
            case GOLDEN_CARROT -> "Golden Carrot";
            case PUFFERFISH -> "Pufferfish";
            case RABBIT_FOOT -> "Rabbit's Foot";
            case REDSTONE -> "Redstone";
            case GLOWSTONE_DUST -> "Glowstone Dust";
            case GUNPOWDER -> "Gunpowder";
            case DRAGON_BREATH -> "Dragon's Breath";
            default -> material.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        };
    }

    /** Full recipe guide lines for chat/guide item. */
    public static List<String> recipeLines() {
        List<String> lines = new ArrayList<>();
        lines.add("<gold><bold>Brewing Recipes");
        lines.add("<gray>Water Bottle + <yellow>Nether Wart <gray>-> <aqua>Awkward Potion");
        for (PotionKind kind : PotionKind.values()) {
            if (!kind.isEffect()) continue;
            lines.add("<gray>Awkward Potion + <yellow>" + ingredientName(kind.getIngredient(), null)
                    + " <gray>-> <aqua>" + kind.getDisplayName() + " Potion");
        }
        lines.add("<gray>Modifiers: <red>Redstone <gray>(Long, 8:00), <yellow>Glowstone Dust <gray>(II, 2:00),");
        lines.add("<gray><white>Gunpowder <gray>or <white>Dragon's Breath <gray>(Splash variant)");
        lines.add("<gray>Enchanted Redstone / Glowstone variants work too.");
        lines.add("<gray>Fuel: <gold>Blaze Powder <gray>- brew time " + (BREW_TIME_MS / 1000) + "s");
        return lines;
    }
}
