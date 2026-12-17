package fun.ascent.skyblock.menus.command.blockGui;

import fun.ascent.common.StringUtility;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.ItemEntity;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.item.component.CustomData;

import java.util.Set;

/** Shared, defensive helpers for the enchanting table and anvil menus. */
final class BlockGuiSupport {

    private static final int PLAYER_INVENTORY_SLOTS = 36;

    private BlockGuiSupport() {}

    static void play(SkyblockPlayer player, String key, float volume, float pitch) {
        if (player == null) return;
        try {
            player.playSound(Sound.sound(Key.key(key), Sound.Source.PLAYER, volume, pitch));
        } catch (Exception ignored) {
            // Sound keys are best-effort and should never break a menu action.
        }
    }

    static void giveOrDrop(SkyblockPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isAir()) return;
        if (player.getInventory().addItemStack(stack)) return;
        try {
            if (player.getInstance() == null) return;
            ItemEntity entity = new ItemEntity(stack);
            entity.setInstance(player.getInstance(), player.getPosition().add(0, 0.5, 0));
        } catch (Exception ignored) {
        }
    }

    static int countMaterial(SkyblockPlayer player, Material material) {
        if (player == null || material == null) return 0;
        PlayerInventory inv = player.getInventory();
        int total = 0;
        int limit = Math.min(PLAYER_INVENTORY_SLOTS, inv.getSize());
        for (int slot = 0; slot < limit; slot++) {
            ItemStack stack = inv.getItemStack(slot);
            if (!stack.isAir() && stack.material() == material) total += stack.amount();
        }
        ItemStack cursor = inv.getCursorItem();
        if (!cursor.isAir() && cursor.material() == material) total += cursor.amount();
        return total;
    }

    static boolean removeMaterial(SkyblockPlayer player, Material material, int amount) {
        if (player == null || material == null || amount <= 0) return amount <= 0;
        if (countMaterial(player, material) < amount) return false;
        PlayerInventory inv = player.getInventory();
        int remaining = amount;
        int limit = Math.min(PLAYER_INVENTORY_SLOTS, inv.getSize());
        for (int slot = 0; slot < limit && remaining > 0; slot++) {
            ItemStack stack = inv.getItemStack(slot);
            if (stack.isAir() || stack.material() != material) continue;
            int take = Math.min(remaining, stack.amount());
            remaining -= take;
            inv.setItemStack(slot, stack.amount() - take <= 0 ? ItemStack.AIR : stack.withAmount(stack.amount() - take));
        }
        if (remaining > 0) {
            ItemStack cursor = inv.getCursorItem();
            if (!cursor.isAir() && cursor.material() == material) {
                int take = Math.min(remaining, cursor.amount());
                remaining -= take;
                inv.setCursorItem(cursor.amount() - take <= 0 ? ItemStack.AIR : cursor.withAmount(cursor.amount() - take));
            }
        }
        return remaining <= 0;
    }

    static CompoundBinaryTag customRoot(ItemStack stack) {
        if (stack == null || stack.isAir()) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.nbt();
    }

    /**
     * SkyblockItem rebuilds lose unknown custom-data keys (runes, dungeon data, etc.).
     * Merge the rebuilt known fields with every unknown tag from the original stack,
     * and keep the original uuid/timestamp identity for unstackable items.
     */
    static ItemStack preserveItemNbt(ItemStack original, ItemStack rebuilt) {
        if (rebuilt == null || rebuilt.isAir()) return rebuilt;
        if (original == null || original.isAir()) return rebuilt;
        CompoundBinaryTag orig = customRoot(original);
        if (orig == null) return rebuilt;
        CompoundBinaryTag base = customRoot(rebuilt);
        CompoundBinaryTag.Builder builder = CompoundBinaryTag.builder();
        Set<String> baseKeys = base == null ? Set.of() : base.keySet();
        if (base != null) builder.put(base);
        for (String key : orig.keySet()) {
            if (!baseKeys.contains(key)) builder.put(key, orig.get(key));
        }
        if (orig.contains("uuid") && baseKeys.contains("uuid")) {
            builder.put("uuid", orig.get("uuid"));
            if (orig.contains("timestamp")) builder.put("timestamp", orig.get("timestamp"));
        }
        if (orig.contains("enchantments") && baseKeys.contains("enchantments")) {
            CompoundBinaryTag oldEnch = orig.getCompound("enchantments");
            CompoundBinaryTag newEnch = base.getCompound("enchantments");
            CompoundBinaryTag.Builder enchBuilder = CompoundBinaryTag.builder().put(newEnch);
            for (String key : oldEnch.keySet()) {
                if (!newEnch.contains(key)) enchBuilder.put(key, oldEnch.get(key));
            }
            builder.put("enchantments", enchBuilder.build());
        }
        ItemStack result = rebuilt.with(DataComponents.CUSTOM_DATA, new CustomData(builder.build()));
        if (orig.contains("custom_name") && original.get(DataComponents.CUSTOM_NAME) != null) {
            result = result.with(DataComponents.CUSTOM_NAME, original.get(DataComponents.CUSTOM_NAME));
        }
        return result;
    }

    static String rawCustomName(ItemStack stack) {
        CompoundBinaryTag root = customRoot(stack);
        if (root == null || !root.contains("custom_name")) return null;
        String value = root.getString("custom_name", "");
        return value.isBlank() ? null : value;
    }

    static ItemStack applyCustomName(ItemStack stack, String rawName) {
        if (stack == null || stack.isAir() || rawName == null || rawName.isBlank()) return stack;
        String clean = rawName.trim();
        CompoundBinaryTag root = customRoot(stack);
        CompoundBinaryTag.Builder builder = CompoundBinaryTag.builder();
        if (root != null) builder.put(root);
        String id = ItemNBT.getItemId(stack);
        if (id != null && (root == null || !root.contains("id"))) builder.putString("id", id);
        builder.putString("custom_name", clean);
        Rarity rarity = Rarity.COMMON;
        if (id != null) {
            SkyblockItem base = ItemRegistry.getItem(id);
            if (base != null) {
                rarity = base.getRarity();
                if (ItemNBT.isRecombobulated(stack) && rarity.getNextRarity() != null) {
                    rarity = rarity.getNextRarity();
                }
            }
        }
        ItemStack named = stack.with(DataComponents.CUSTOM_DATA, new CustomData(builder.build()));
        return named.with(DataComponents.CUSTOM_NAME, coloredLiteralName(rarity.getColor(), clean));
    }

    static Component coloredLiteralName(String colorTag, String rawName) {
        return StringUtility.text((colorTag == null ? "<white>" : colorTag) + StringUtility.escapeMiniMessage(rawName));
    }

    static Component coloredLiteralName(Rarity rarity, String rawName) {
        return coloredLiteralName(rarity == null ? "<white>" : rarity.getColor(), rawName);
    }
}
