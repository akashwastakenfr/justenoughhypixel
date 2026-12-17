package fun.ascent.skyblock.slayer;

import fun.ascent.skyblock.entity.display.DroppedItemEntity;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.item.items.ItemDefinitions;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.instance.Instance;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

/** Builds authentic Slayer item stacks with safe fallbacks when the API cache is unavailable. */
public final class SlayerItemStacks {

    private SlayerItemStacks() {
    }

    public static ItemStack dropStack(SlayerDrop drop, int amount) {
        ItemStack stack = create(drop.itemId(), drop.displayName(), drop.fallbackMaterial(), drop.fallbackRarity());
        return stack.withAmount(Math.clamp(amount, 1, 64));
    }

    public static ItemStack create(String itemId, String displayName, Material fallbackMaterial, Rarity fallbackRarity) {
        SkyblockItem registered = null;
        try {
            registered = ItemRegistry.getItem(itemId);
        } catch (RuntimeException ignored) {
        }
        if (registered != null) {
            return registered.buildItemStack();
        }

        SkyblockItem.Builder builder = SkyblockItem.builder(itemId, fallbackMaterial, fallbackRarity)
                .displayName(displayName);
        ItemDefinition definition = ItemDefinitions.get(itemId);
        if (definition != null) {
            try {
                builder = definition.apply(builder);
            } catch (RuntimeException ignored) {
            }
        }
        return builder.build().buildItemStack();
    }

    public static boolean giveOrDrop(SkyblockPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isAir()) return false;
        try {
            if (player.getInventory().addItemStack(stack)) return true;
        } catch (RuntimeException ignored) {
        }
        Instance instance = player.getInstance();
        if (instance == null) return false;
        try {
            DroppedItemEntity dropped = new DroppedItemEntity(stack, player);
            dropped.setInstance(instance, player.getPosition());
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public static void dropAt(SkyblockPlayer owner, Instance instance, Pos pos, ItemStack stack) {
        if (owner == null || instance == null || pos == null || stack == null || stack.isAir()) return;
        DroppedItemEntity dropped = new DroppedItemEntity(stack, owner);
        dropped.setInstance(instance, pos);
    }
}
