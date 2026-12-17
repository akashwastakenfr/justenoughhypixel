package fun.ascent.skyblock.brewing;

import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.MinecraftServer;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import static fun.ascent.common.StringUtility.text;

/**
 * Potion Bag: 27-slot persistent storage for brewed potions, God Potions,
 * Dungeon Potions and vanilla potion items. Non-potion items are rejected.
 */
public final class PotionBagMenu {

    private final SkyblockPlayer player;
    private final Inventory inventory;
    private boolean closed;
    private long lastFullMessage;

    private PotionBagMenu(SkyblockPlayer player) {
        this.player = player;
        this.inventory = new Inventory(InventoryType.CHEST_3_ROW, Component.text("Potion Bag"));
    }

    public static void open(SkyblockPlayer player) {
        if (player == null) return;
        new PotionBagMenu(player).init();
    }

    private void init() {
        ItemStack[] stored = PotionBagData.load(player.getUuid());
        for (int i = 0; i < PotionBagData.SIZE; i++) {
            inventory.setItemStack(i, stored[i] == null ? ItemStack.AIR : stored[i]);
        }
        inventory.eventNode().addListener(InventoryPreClickEvent.class, this::onPreClick);
        player.openInventory(inventory);
    }

    private static boolean isShift(Click click) {
        return click instanceof Click.LeftShift || click instanceof Click.RightShift;
    }

    private void onPreClick(InventoryPreClickEvent event) {
        if (closed) return;
        int slot = event.getSlot();
        Click click = event.getClick();
        if (slot < 0) {
            event.setCancelled(true);
            return;
        }
        int size = inventory.getSize();
        if (slot >= size) {
            if (isShift(click)) {
                event.setCancelled(true);
                int playerSlot = slot - size;
                if (playerSlot >= 0 && playerSlot < 36) storeFromPlayer(playerSlot);
            }
            return;
        }

        event.setCancelled(true);
        ItemStack current = inventory.getItemStack(slot);
        if (isShift(click)) {
            moveOut(slot, current);
            return;
        }
        PlayerInventory pinv = player.getInventory();
        ItemStack cursor = pinv.getCursorItem();
        if (click instanceof Click.Left) {
            handleLeft(slot, current, cursor, pinv);
        } else if (click instanceof Click.Right) {
            handleRight(slot, current, cursor, pinv);
        }
    }

    private void handleLeft(int slot, ItemStack current, ItemStack cursor, PlayerInventory pinv) {
        if (cursor.isAir()) {
            if (current.isAir()) return;
            inventory.setItemStack(slot, ItemStack.AIR);
            pinv.setCursorItem(current);
            persist();
            return;
        }
        if (!BrewingItems.isBagAllowed(cursor)) {
            rejectNonPotion();
            return;
        }
        if (current.isAir()) {
            inventory.setItemStack(slot, cursor);
            pinv.setCursorItem(ItemStack.AIR);
        } else if (BrewingItems.isBagAllowed(current)) {
            inventory.setItemStack(slot, cursor);
            pinv.setCursorItem(current);
        } else {
            return;
        }
        persist();
    }

    private void handleRight(int slot, ItemStack current, ItemStack cursor, PlayerInventory pinv) {
        if (cursor.isAir()) {
            if (current.isAir()) return;
            int take = (current.amount() + 1) / 2;
            inventory.setItemStack(slot, current.amount() - take <= 0
                    ? ItemStack.AIR : current.withAmount(current.amount() - take));
            pinv.setCursorItem(current.withAmount(take));
            persist();
            return;
        }
        if (!BrewingItems.isBagAllowed(cursor)) {
            rejectNonPotion();
            return;
        }
        if (current.isAir()) {
            inventory.setItemStack(slot, cursor.withAmount(1));
            pinv.setCursorItem(cursor.amount() <= 1 ? ItemStack.AIR : cursor.withAmount(cursor.amount() - 1));
            persist();
        } else if (current.isSimilar(cursor) && current.amount() < current.material().maxStackSize()) {
            inventory.setItemStack(slot, current.withAmount(current.amount() + 1));
            pinv.setCursorItem(cursor.amount() <= 1 ? ItemStack.AIR : cursor.withAmount(cursor.amount() - 1));
            persist();
        }
    }

    private void storeFromPlayer(int playerSlot) {
        ItemStack src = player.getInventory().getItemStack(playerSlot);
        if (src == null || src.isAir()) return;
        if (!BrewingItems.isBagAllowed(src)) {
            rejectNonPotion();
            return;
        }
        int free = -1;
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItemStack(i).isAir()) {
                free = i;
                break;
            }
        }
        if (free < 0) {
            fullMessage();
            return;
        }
        inventory.setItemStack(free, src);
        player.getInventory().setItemStack(playerSlot, ItemStack.AIR);
        persist();
        clickSound();
    }

    private void moveOut(int slot, ItemStack current) {
        if (current == null || current.isAir()) return;
        try {
            if (player.getInventory().addItemStack(current)) {
                inventory.setItemStack(slot, ItemStack.AIR);
                persist();
                clickSound();
            } else {
                fullMessage();
            }
        } catch (Throwable ignored) {
        }
    }

    private void persist() {
        ItemStack[] snapshot = PotionBagData.empty();
        for (int i = 0; i < PotionBagData.SIZE && i < inventory.getSize(); i++) {
            snapshot[i] = inventory.getItemStack(i);
        }
        PotionBagData.save(player.getUuid(), snapshot);
    }

    private void clickSound() {
        try {
            player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f));
        } catch (Throwable ignored) {
        }
    }

    private void rejectNonPotion() {
        player.sendMessage(text("<red>Only potions can be stored in the Potion Bag!"));
    }

    private void fullMessage() {
        long now = System.currentTimeMillis();
        if (now - lastFullMessage < 1000L) return;
        lastFullMessage = now;
        player.sendMessage(text("<red>Potion Bag or inventory is full!"));
    }
}
