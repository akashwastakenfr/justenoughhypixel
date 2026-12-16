package fun.ascent.skyblock.events.impl;

import fun.ascent.skyblock.crafting.RecipeRegistry;
import fun.ascent.skyblock.crafting.SkyblockRecipe;
import fun.ascent.skyblock.events.PlayerCraftItemEvent;
import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.MinecraftServer;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.Locale;

import static fun.ascent.common.StringUtility.text;
import static net.kyori.adventure.sound.Sound.sound;

/**
 * Implements vanilla 2x2 crafting in the player's own inventory using the
 * SkyBlock recipe registry. Minestom itself has no crafting-grid logic.
 *
 * Minestom PlayerInventory slots:
 *   36 = crafting result, 37-40 = 2x2 grid, 0-35 = hotbar + main inventory.
 */
public class PlayerInventoryCraftEvent extends SEvent<InventoryPreClickEvent> {

    private static final int RESULT_SLOT = 36;
    private static final int[] GRID_SLOTS = {37, 38, 39, 40};

    @Override
    public void onEvent(InventoryPreClickEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
        if (!(event.getInventory() instanceof PlayerInventory inventory)) return;
        if (player.getOpenInventory() != null) return;

        int slot = event.getSlot();
        if (slot == RESULT_SLOT) {
            event.setCancelled(true);
            handleResultClick(player, inventory, event.getClick());
            return;
        }

        if (slot >= GRID_SLOTS[0] && slot <= GRID_SLOTS[3]) {
            MinecraftServer.getSchedulerManager().scheduleNextTick(() -> updateResult(player, inventory));
            return;
        }

        if (event.getClick() instanceof Click.LeftDrag
                || event.getClick() instanceof Click.RightDrag
                || event.getClick() instanceof Click.MiddleDrag) {
            MinecraftServer.getSchedulerManager().scheduleNextTick(() -> updateResult(player, inventory));
        }
    }

    private static void handleResultClick(SkyblockPlayer player, PlayerInventory inventory, Click click) {
        SkyblockRecipe recipe = findRecipe(inventory);
        if (recipe == null) return;

        SkyblockRecipe.CraftingResult craftResult = recipe.getCanCraft().apply(player);
        if (!craftResult.allowed()) {
            player.sendMessage(text("<red>" + craftResult.errorMessage()));
            player.playSound(sound(net.minestom.server.sound.SoundEvent.ENTITY_VILLAGER_NO,
                    net.kyori.adventure.sound.Sound.Source.MASTER, 1f, 1f));
            return;
        }

        ItemStack result = buildResult(recipe, player);
        if (result == null || result.isAir()) return;

        boolean shift = click instanceof Click.LeftShift || click instanceof Click.RightShift;
        if (shift) {
            int crafted = 0;
            while (crafted < 64) {
                SkyblockRecipe current = findRecipe(inventory);
                if (current == null) break;
                if (!current.getCanCraft().apply(player).allowed()) break;
                ItemStack currentResult = buildResult(current, player);
                if (currentResult == null || currentResult.isAir()) break;
                if (!canFit(player.getInventory(), currentResult)) {
                    if (crafted == 0) player.sendMessage(text("<red>Your inventory is full!"));
                    break;
                }
                consumeRecipe(inventory, current);
                player.getInventory().addItemStack(currentResult);
                fireCraftEvent(player, current, currentResult);
                crafted++;
            }
        } else {
            ItemStack cursor = inventory.getCursorItem();
            if (cursor.isAir()) {
                consumeRecipe(inventory, recipe);
                inventory.setCursorItem(result);
                fireCraftEvent(player, recipe, result);
            } else if (cursor.isSimilar(result)
                    && cursor.amount() + result.amount() <= cursor.material().maxStackSize()) {
                consumeRecipe(inventory, recipe);
                inventory.setCursorItem(cursor.withAmount(cursor.amount() + result.amount()));
                fireCraftEvent(player, recipe, result);
            } else {
                return;
            }
        }

        updateResult(player, inventory);
    }

    private static void fireCraftEvent(SkyblockPlayer player, SkyblockRecipe recipe, ItemStack crafted) {
        if (player.getActiveProfile() != null) {
            player.getActiveProfile().registerMinionCraft(player, recipe.getResultItemId());
        }
        MinecraftServer.getGlobalEventHandler().call(new PlayerCraftItemEvent(player, crafted));
        player.playSound(sound(net.minestom.server.sound.SoundEvent.BLOCK_NOTE_BLOCK_PLING,
                net.kyori.adventure.sound.Sound.Source.MASTER, 1f, 1.2f));
    }

    private static void updateResult(SkyblockPlayer player, PlayerInventory inventory) {
        if (!player.isOnline() || player.getInventory() != inventory) return;

        SkyblockRecipe recipe = findRecipe(inventory);
        ItemStack preview = ItemStack.AIR;
        if (recipe != null) {
            ItemStack result = buildResult(recipe, player);
            if (result != null) {
                preview = result;
            }
        }
        if (!inventory.getItemStack(RESULT_SLOT).equals(preview)) {
            inventory.setItemStack(RESULT_SLOT, preview);
        }
    }

    private static SkyblockRecipe findRecipe(PlayerInventory inventory) {
        ItemStack[] grid = new ItemStack[9];
        for (int i = 0; i < 9; i++) grid[i] = ItemStack.AIR;
        grid[0] = inventory.getItemStack(GRID_SLOTS[0]);
        grid[1] = inventory.getItemStack(GRID_SLOTS[1]);
        grid[3] = inventory.getItemStack(GRID_SLOTS[2]);
        grid[4] = inventory.getItemStack(GRID_SLOTS[3]);
        return RecipeRegistry.findMatch(grid);
    }

    private static ItemStack buildResult(SkyblockRecipe recipe, SkyblockPlayer player) {
        SkyblockItem resultItem = ItemRegistry.getItem(recipe.getResultItemId());
        if (resultItem != null) {
            return resultItem.buildItemStack(player).withAmount(recipe.getResultAmount());
        }
        Material material = Material.fromKey("minecraft:" + recipe.getResultItemId().toLowerCase(Locale.ROOT));
        if (material == null) {
            material = Material.fromKey(recipe.getResultItemId().toLowerCase(Locale.ROOT));
        }
        if (material == null || material == Material.AIR) return null;
        return ItemRegistry.createSkyblockOrVanillaStack(material, recipe.getResultAmount());
    }

    private static void consumeRecipe(PlayerInventory inventory, SkyblockRecipe recipe) {
        Inventory temp = new Inventory(InventoryType.CHEST_1_ROW, text(""));
        for (int i = 0; i < 9; i++) temp.setItemStack(i, ItemStack.AIR);
        temp.setItemStack(0, inventory.getItemStack(GRID_SLOTS[0]));
        temp.setItemStack(1, inventory.getItemStack(GRID_SLOTS[1]));
        temp.setItemStack(3, inventory.getItemStack(GRID_SLOTS[2]));
        temp.setItemStack(4, inventory.getItemStack(GRID_SLOTS[3]));

        recipe.consume(temp, new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8});

        inventory.setItemStack(GRID_SLOTS[0], temp.getItemStack(0));
        inventory.setItemStack(GRID_SLOTS[1], temp.getItemStack(1));
        inventory.setItemStack(GRID_SLOTS[2], temp.getItemStack(3));
        inventory.setItemStack(GRID_SLOTS[3], temp.getItemStack(4));
    }

    private static boolean canFit(PlayerInventory inventory, ItemStack result) {
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (stack.isAir()) return true;
            if (stack.isSimilar(result)
                    && stack.amount() + result.amount() <= stack.material().maxStackSize()) {
                return true;
            }
        }
        return false;
    }
}
