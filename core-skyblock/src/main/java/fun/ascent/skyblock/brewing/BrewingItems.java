package fun.ascent.skyblock.brewing;

import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.item.SkyblockItem;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.text.Component;
import net.minestom.server.color.Color;
import net.minestom.server.component.DataComponents;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.item.component.AttributeList;
import net.minestom.server.item.component.CustomData;
import net.minestom.server.item.component.PotionContents;
import net.minestom.server.item.component.TooltipDisplay;
import net.minestom.server.potion.PotionType;
import net.minestom.server.tag.Tag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static fun.ascent.common.StringUtility.text;

/** Item stack creation / inspection helpers for brewed potions and universal items. */
public final class BrewingItems {

    public static final String ITEM_ID = "BREWING_POTION";
    public static final Tag<String> BREWING_TAG = Tag.String("brewing");

    private static final Tag<String> ID_TAG = Tag.String("id");
    private static final TooltipDisplay TOOLTIP_DISPLAY = new TooltipDisplay(false, Set.of(
            DataComponents.ATTRIBUTE_MODIFIERS,
            DataComponents.POTION_CONTENTS
    ));
    private static final Pattern TRAILING_LEVEL = Pattern.compile("^([a-z_]+?)([123])$");

    public record UniversalDef(String id, Material material, String color, String name, List<String> lore) {}

    private static final Map<String, UniversalDef> UNIVERSAL = new LinkedHashMap<>();

    static {
        UNIVERSAL.put("enchanted_redstone", new UniversalDef("ENCHANTED_REDSTONE", Material.REDSTONE, "<red>",
                "Enchanted Redstone", List.of(
                        "<gray>Alchemy catalyst.",
                        "<gray>Use in place of <red>Redstone <gray>at a",
                        "<gray>Brewing Stand to extend potions to <green>8:00<gray>.")));
        UNIVERSAL.put("enchanted_redstone_lamp", new UniversalDef("ENCHANTED_REDSTONE_LAMP", Material.REDSTONE_LAMP, "<gold>",
                "Enchanted Redstone Lamp", List.of(
                        "<gray>A lamp powered by enchanted redstone.",
                        "<gray>Can be used as a <red>Redstone <gray>catalyst",
                        "<gray>in a Brewing Stand.")));
        UNIVERSAL.put("enchanted_glowstone_dust", new UniversalDef("ENCHANTED_GLOWSTONE_DUST", Material.GLOWSTONE_DUST, "<yellow>",
                "Enchanted Glowstone Dust", List.of(
                        "<gray>Alchemy catalyst.",
                        "<gray>Use in place of <yellow>Glowstone Dust <gray>at a",
                        "<gray>Brewing Stand to upgrade potions to <light_purple>II<gray>.")));
        UNIVERSAL.put("enchanted_glowstone", new UniversalDef("ENCHANTED_GLOWSTONE", Material.GLOWSTONE, "<gold>",
                "Enchanted Glowstone", List.of(
                        "<gray>Compressed glowstone.",
                        "<gray>Can be used as a <yellow>Glowstone Dust <gray>catalyst",
                        "<gray>in a Brewing Stand.")));
        UNIVERSAL.put("book_of_stats", new UniversalDef("BOOK_OF_STATS", Material.BOOK, "<gold>",
                "Book of Stats", List.of(
                        "<gray>Universal item modifier.",
                        "<gray>Apply to a weapon or armor piece in an",
                        "<gray>Anvil to track its kills.")));
        UNIVERSAL.put("art_of_peace", new UniversalDef("THE_ART_OF_PEACE", Material.BOOK, "<aqua>",
                "The Art of Peace", List.of(
                        "<gray>Universal item modifier.",
                        "<gray>Apply to armor in an Anvil to gain",
                        "<gray>bonus stats from its rarity.")));
        UNIVERSAL.put("fuming_potato_book", new UniversalDef("FUMING_POTATO_BOOK", Material.BOOK, "<gold>",
                "Fuming Potato Book", List.of(
                        "<gray>Universal item modifier.",
                        "<gray>Apply to an item that already has",
                        "<gray>10 Hot Potato Books in an Anvil.")));
        UNIVERSAL.put("hot_potato_book", new UniversalDef("HOT_POTATO_BOOK", Material.BOOK, "<gold>",
                "Hot Potato Book", List.of(
                        "<gray>Universal item modifier.",
                        "<gray>Apply to armor or weapons in an Anvil.")));
    }

    private BrewingItems() {}

    // ------------------------------------------------------------------
    // Brewed potion stacks
    // ------------------------------------------------------------------

    public static boolean isBrewingPotion(ItemStack stack) {
        return stack != null && !stack.isAir() && ITEM_ID.equals(ItemNBT.getItemId(stack));
    }

    public static PotionState getState(ItemStack stack) {
        if (!isBrewingPotion(stack)) return null;
        try {
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            if (data == null) return null;
            String raw = data.getTag(BREWING_TAG);
            return PotionState.parse(raw);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static ItemStack createStack(PotionState state) {
        return createStack(state, 1);
    }

    public static ItemStack createStack(PotionState state, int amount) {
        if (state == null) return ItemStack.AIR;
        Material material = state.kind().isEffect() && state.splash() ? Material.SPLASH_POTION : Material.POTION;
        List<Component> lore = new ArrayList<>();
        for (String line : potionLore(state)) lore.add(text(line));
        CompoundBinaryTag.Builder tag = CompoundBinaryTag.builder()
                .putString("id", ITEM_ID)
                .putString("brewing", state.serialize());
        return ItemStack.builder(material)
                .amount(Math.max(1, amount))
                .set(DataComponents.CUSTOM_NAME, text(state.nameColor() + state.displayName()))
                .set(DataComponents.LORE, lore)
                .set(DataComponents.ATTRIBUTE_MODIFIERS, AttributeList.EMPTY)
                .set(DataComponents.TOOLTIP_DISPLAY, TOOLTIP_DISPLAY)
                .set(DataComponents.POTION_CONTENTS, new PotionContents(PotionType.fromKey("minecraft:water"), new Color(state.kind().getColorRgb())))
                .set(DataComponents.CUSTOM_DATA, new CustomData(tag.build()))
                .maxStackSize(1)
                .build();
    }

    public static List<String> potionLore(PotionState state) {
        List<String> lines = new ArrayList<>();
        PotionKind kind = state.kind();
        if (kind == PotionKind.WATER) {
            lines.add("<gray>Base potion for brewing.");
            lines.add("");
            lines.add("<gray>Brew with <yellow>Nether Wart<gray> to make an");
            lines.add("<gray>Awkward Potion.");
            lines.add("");
            lines.add("<red>Cannot be drunk.");
            return lines;
        }
        if (kind == PotionKind.AWKWARD) {
            lines.add("<gray>Base potion for brewing.");
            lines.add("");
            lines.add("<gray>Brew with an ingredient to make an");
            lines.add("<gray>effect potion.");
            lines.add("");
            lines.add("<red>Cannot be drunk.");
            return lines;
        }
        lines.add("<gray>Grants:");
        for (String line : kind.effectLore(state.level())) lines.add(" " + line);
        lines.add("");
        if (kind.isInstant()) {
            lines.add("<gray>Instant");
        } else {
            lines.add("<gray>Duration: <green>" + state.durationText());
        }
        if (state.extended()) lines.add("<gray>Extended with Redstone.");
        if (state.level() > 1) lines.add("<gray>Upgraded with Glowstone Dust.");
        if (state.splash()) lines.add("<gray>Splash Potion (drinkable).");
        lines.add("");
        lines.add("<yellow>Right-click to drink!");
        return lines;
    }

    // ------------------------------------------------------------------
    // Generic menu icon
    // ------------------------------------------------------------------

    public static ItemStack icon(Material material, String name, List<String> lore) {
        List<Component> loreComponents = new ArrayList<>();
        for (String line : lore) loreComponents.add(text(line));
        return ItemStack.builder(material)
                .set(DataComponents.CUSTOM_NAME, text(name))
                .set(DataComponents.LORE, loreComponents)
                .set(DataComponents.ATTRIBUTE_MODIFIERS, AttributeList.EMPTY)
                .set(DataComponents.TOOLTIP_DISPLAY, TOOLTIP_DISPLAY)
                .build();
    }

    public static ItemStack icon(Material material, String name, String... lore) {
        return icon(material, name, List.of(lore));
    }

    // ------------------------------------------------------------------
    // Command token parsing
    // ------------------------------------------------------------------

    /** Parses "speed", "speed2", "long_speed", "splash_speed2", "awkward", "water", ... */
    public static PotionState parseGiveToken(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String norm = raw.toLowerCase(Locale.ROOT).trim().replace('-', '_').replace(':', '_');
        boolean splash = false;
        boolean extended = false;
        int level = 1;
        List<String> base = new ArrayList<>();
        for (String token : norm.split("_+")) {
            if (token.isEmpty()) continue;
            switch (token) {
                case "splash", "gunpowder" -> { splash = true; continue; }
                case "long", "extended", "redstone" -> { extended = true; continue; }
                case "1", "i" -> { level = 1; continue; }
                case "2", "ii" -> { level = 2; continue; }
                case "3", "iii" -> { level = 2; continue; }
                default -> {}
            }
            Matcher m = TRAILING_LEVEL.matcher(token);
            if (m.matches()) {
                base.add(m.group(1));
                level = Integer.parseInt(m.group(2)) >= 2 ? 2 : 1;
            } else {
                base.add(token);
            }
        }
        String kindId = String.join("_", base);
        PotionKind kind = PotionKind.fromId(kindId);
        if (kind == null) return null;
        return new PotionState(kind, level, extended, splash);
    }

    public static String normalizeUniversalToken(String raw) {
        if (raw == null) return null;
        String norm = raw.toLowerCase(Locale.ROOT).trim().replace('-', '_').replace(' ', '_');
        if (UNIVERSAL.containsKey(norm)) return norm;
        if (norm.equals("art_of_peace")) return "art_of_peace";
        if (norm.equals("the_art_of_peace")) return "art_of_peace";
        if (norm.equals("glowstone_lamp")) return "enchanted_redstone_lamp";
        return null;
    }

    public static ItemStack createUniversalStack(String token) {
        String key = normalizeUniversalToken(token);
        if (key == null) return null;
        UniversalDef def = UNIVERSAL.get(key);
        if (def == null) return null;
        try {
            SkyblockItem item = ItemRegistry.getItem(def.id());
            if (item != null) return item.buildItemStack();
        } catch (Throwable ignored) {
        }
        // Fallback stack when the API registry is not loaded (still usable in Anvil / Brewing).
        List<Component> lore = new ArrayList<>();
        for (String line : def.lore()) lore.add(text(line));
        CompoundBinaryTag tag = CompoundBinaryTag.builder().putString("id", def.id()).build();
        return ItemStack.builder(def.material())
                .set(DataComponents.CUSTOM_NAME, text(def.color() + def.name()))
                .set(DataComponents.LORE, lore)
                .set(DataComponents.ATTRIBUTE_MODIFIERS, AttributeList.EMPTY)
                .set(DataComponents.TOOLTIP_DISPLAY, TOOLTIP_DISPLAY)
                .set(DataComponents.CUSTOM_DATA, new CustomData(tag))
                .build();
    }

    public static List<String> universalTokens() {
        return new ArrayList<>(UNIVERSAL.keySet());
    }

    // ------------------------------------------------------------------
    // Potion Bag helpers
    // ------------------------------------------------------------------

    /** Potions, God Potions, Dungeon Potions and vanilla potion items may be stored. */
    public static boolean isBagAllowed(ItemStack stack) {
        if (stack == null || stack.isAir()) return false;
        if (isBrewingPotion(stack)) return true;
        String id = ItemNBT.getItemId(stack);
        if (id != null) {
            String upper = id.toUpperCase(Locale.ROOT);
            if (upper.equals("GOD_POTION") || upper.equals("GOD_POTION_2")) return true;
            if (upper.startsWith("DUNGEON_POTION_")) return true;
            if (upper.contains("POTION")) return true;
        }
        Material material = stack.material();
        return material == Material.POTION || material == Material.SPLASH_POTION
                || material == Material.LINGERING_POTION;
    }
}
