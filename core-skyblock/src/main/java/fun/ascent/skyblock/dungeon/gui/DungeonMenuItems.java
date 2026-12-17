package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.common.StringUtility;
import fun.ascent.common.item.ItemStackCreator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;

import static net.minestom.server.component.DataComponents.CUSTOM_NAME;
import static net.minestom.server.component.DataComponents.LORE;

/**
 * Shared helpers for the dungeon NPC menus (Ophelia, Malik, Mort).
 * Text is written with legacy color codes copied 1:1 from the Hypixel wiki
 * minetip dumps and converted to MiniMessage.
 */
final class DungeonMenuItems {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.builder().postProcessor(
            comp -> comp.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)
    ).build();

    // Central icon mapping for NPC menus. No offline skin textures are
    // available for the custom heads, so these are the closest vanilla
    // material approximations (names/lore still match the wiki).
    static final Material ICON_QUIVER = Material.ARROW;
    static final Material ICON_ZOMBIE_HEART = Material.ZOMBIE_HEAD;
    static final Material ICON_WITHER_ESSENCE = Material.WITHER_SKELETON_SKULL;
    static final Material ICON_UNDEAD_ESSENCE = Material.GHAST_TEAR;
    static final Material ICON_ENTRANCE_FLOOR = Material.IRON_DOOR;
    static final Material ICON_NORMAL_FLOOR = Material.ZOMBIE_HEAD;
    static final Material ICON_MASTER_FLOOR = Material.WITHER_SKELETON_SKULL;
    static final Material ICON_REDSTONE_KEY = Material.REDSTONE_BLOCK;
    static final Material ICON_RULES_GHOST = Material.SKELETON_SKULL;
    static final Material ICON_CLASS_HEALER = Material.SPLASH_POTION;
    static final Material ICON_CLASS_MAGE = Material.BLAZE_ROD;
    static final Material ICON_CLASS_BERSERK = Material.IRON_SWORD;
    static final Material ICON_CLASS_ARCHER = Material.BOW;
    static final Material ICON_CLASS_TANK = Material.LEATHER_CHESTPLATE;

    private DungeonMenuItems() {}

    static Component msg(String legacy) {
        // Escape literal angle brackets (e.g. "<class>", "<floor>") before
        // converting legacy color codes to MiniMessage.
        String safe = legacy.replace("<", "\\<").replace(">", "\\>");
        return MINI_MESSAGE.deserialize(StringUtility.toMiniMessage(safe));
    }

    static List<Component> lore(List<String> legacyLines) {
        List<Component> out = new ArrayList<>(legacyLines.size());
        for (String line : legacyLines) out.add(msg(line));
        return out;
    }

    static ItemStack filler() {
        return ItemStack.builder(Material.BLACK_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
    }

    static void fill(Inventory inv) {
        ItemStack filler = filler();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);
    }

    static ItemStack stack(String title, Material material, String... legacyLore) {
        return stack(title, material, 1, List.of(legacyLore));
    }

    static ItemStack stack(String title, Material material, List<String> legacyLore) {
        return stack(title, material, 1, legacyLore);
    }

    static ItemStack stack(String title, Material material, int amount, List<String> legacyLore) {
        ItemStack.Builder builder = ItemStack.builder(material)
                .amount(amount)
                .set(CUSTOM_NAME, msg(title))
                .set(LORE, lore(legacyLore));
        return ItemStackCreator.clearAttributes(builder).build();
    }

    static ItemStack closeButton() {
        return stack("§cClose", Material.BARRIER);
    }

    static ItemStack goBack(String legacyTarget) {
        return stack("§aGo Back", Material.ARROW, "§7To " + legacyTarget);
    }
}
