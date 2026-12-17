package fun.ascent.skyblock.auction;

import fun.ascent.common.StringUtility;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.component.DataComponents;
import net.minestom.server.event.inventory.InventoryCloseEvent;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.item.component.TooltipDisplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static fun.ascent.common.StringUtility.text;

/**
 * Shared GUI plumbing for the Auction House menus: menu binding, click
 * dispatch, cancel-all protection, item/lore helpers and sounds.
 */
final class AuctionUi {

    interface ClickHandler {
        void handle(SkyblockPlayer player, Inventory inventory, int slot, Click click, boolean top);
    }

    enum BackTarget {
        BROWSE, BIDS, MANAGE, MAIN
    }

    record ActiveMenu(Inventory inventory, ClickHandler handler, Runnable onClose) {
    }

    static final Map<UUID, ActiveMenu> ACTIVE = new ConcurrentHashMap<>();
    private static final Set<UUID> PRESERVE_CLOSE = ConcurrentHashMap.newKeySet();

    private AuctionUi() {
    }

    static void bind(SkyblockPlayer player, Inventory inventory, ClickHandler handler, Runnable onClose) {
        PRESERVE_CLOSE.remove(player.getUuid());
        ACTIVE.put(player.getUuid(), new ActiveMenu(inventory, handler, onClose));
        player.openInventory(inventory);
    }

    static void bind(SkyblockPlayer player, Inventory inventory, ClickHandler handler) {
        bind(player, inventory, handler, null);
    }

    /** Close the current auction menu before opening a sign editor without running its close cleanup. */
    static void closeForSign(SkyblockPlayer player) {
        PRESERVE_CLOSE.add(player.getUuid());
        player.closeInventory();
    }

    static void clearPlayer(UUID uuid) {
        if (uuid == null) return;
        ACTIVE.remove(uuid);
        PRESERVE_CLOSE.remove(uuid);
        AuctionBrowserMenu.clearState(uuid);
        AuctionCreateMenu.clearSession(uuid);
        AuctionViewMenu.clearState(uuid);
    }

    static void handlePreClick(InventoryPreClickEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
        ActiveMenu active = ACTIVE.get(player.getUuid());
        if (active == null) return;
        if (player.getOpenInventory() != active.inventory()) return;
        // Always cancel: prevents taking GUI icons, shift-clicking, dragging, hotbar swaps.
        event.setCancelled(true);
        boolean top = event.getInventory() == active.inventory();
        if (!top && event.getInventory() != player.getInventory()) return;
        try {
            active.handler().handle(player, active.inventory(), event.getSlot(), event.getClick(), top);
        } catch (Exception e) {
            System.err.println("[AuctionHouse] Menu click error: " + e);
            e.printStackTrace();
        }
    }

    static void handleClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
        UUID uuid = player.getUuid();
        ActiveMenu active = ACTIVE.get(uuid);
        if (active == null || active.inventory() != event.getInventory()) return;
        ACTIVE.remove(uuid, active);
        if (PRESERVE_CLOSE.remove(uuid)) return;
        if (active.onClose() != null) {
            try {
                active.onClose().run();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    // ------------------------------------------------------------------
    // Item / lore helpers
    // ------------------------------------------------------------------

    static ItemStack filler(Material material) {
        return ItemStack.builder(material)
                .set(DataComponents.CUSTOM_NAME, Component.empty())
                .set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, Set.of()))
                .build();
    }

    static ItemStack icon(Material material, String name, List<String> loreLines) {
        List<Component> lore = new ArrayList<>();
        for (String line : loreLines) lore.add(text(line));
        return ItemStack.builder(material)
                .set(DataComponents.CUSTOM_NAME, text(name))
                .set(DataComponents.LORE, lore)
                .set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(false, Set.of()))
                .build();
    }

    static ItemStack glowing(ItemStack stack) {
        return stack.with(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    /** Append extra lore lines to an existing item stack (preserves all NBT/components). */
    static ItemStack appendLore(ItemStack base, List<Component> extra) {
        List<Component> existing = base.get(DataComponents.LORE);
        List<Component> all = new ArrayList<>();
        if (existing != null && !existing.isEmpty()) {
            all.addAll(existing);
            all.add(Component.empty());
        }
        all.addAll(extra);
        return base.with(DataComponents.LORE, all);
    }

    static List<Component> lines(String... miniMessageLines) {
        List<Component> out = new ArrayList<>();
        for (String line : miniMessageLines) out.add(text(line));
        return out;
    }

    static String displayItemName(AuctionItem listing) {
        return AuctionRegistry.itemLabel(listing);
    }

    static String timeLeft(AuctionItem listing) {
        long remaining = listing.endTime - System.currentTimeMillis();
        if (remaining <= 0) return "Ended";
        return StringUtility.formatTimeLeft(remaining);
    }

    /**
     * Base item stack for a listing. Uses the lossless stored item when still
     * present, otherwise a named paper placeholder (after physical delivery).
     */
    static ItemStack baseDisplay(AuctionItem listing) {
        if (listing.itemStack != null && !listing.itemStack.isAir()) {
            return listing.itemStack;
        }
        return ItemStack.builder(Material.PAPER)
                .set(DataComponents.CUSTOM_NAME, text(displayItemName(listing)))
                .set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(false, Set.of()))
                .build();
    }

    /** Browser tile stack: original Skyblock item + Hypixel-style auction lore. */
    static ItemStack browseDisplay(AuctionItem listing) {
        List<String> lore = new ArrayList<>();
        lore.add("<gray>Seller: <white>" + AuctionRegistry.escape(listing.sellerName));
        if (listing.bin) {
            lore.add("<gray>Price: <gold>" + AuctionRegistry.coins(listing.price) + " coins");
            lore.add("<gray>Type: <aqua>Buy It Now");
        } else {
            if (listing.highestBidder != null) {
                lore.add("<gray>Top Bid: <gold>" + AuctionRegistry.coins(listing.highestBid) + " coins <gray>(<white>"
                        + listing.bids.size() + " bid" + (listing.bids.size() == 1 ? "" : "s") + "<gray>)");
            } else {
                lore.add("<gray>Top Bid: <gold>None");
            }
            lore.add("<gray>Starting Bid: <gold>" + AuctionRegistry.coins(listing.price) + " coins");
        }
        lore.add("<gray>Ends in: <yellow>" + timeLeft(listing));
        lore.add("");
        lore.add("<yellow>Click to view!");
        List<Component> extra = new ArrayList<>();
        for (String line : lore) extra.add(text(line));
        return appendLore(baseDisplay(listing), extra);
    }

    // ------------------------------------------------------------------
    // Sounds
    // ------------------------------------------------------------------

    static void play(SkyblockPlayer player, String key, float volume, float pitch) {
        try {
            player.playSound(Sound.sound(Key.key(key), Sound.Source.PLAYER, volume, pitch));
        } catch (Exception ignored) {
        }
    }

    static void clickSound(SkyblockPlayer player) {
        play(player, "ui.button.click", 0.7f, 1.0f);
    }

    static void successSound(SkyblockPlayer player) {
        play(player, "entity.experience_orb.pickup", 1.0f, 1.1f);
    }

    static void errorSound(SkyblockPlayer player) {
        play(player, "entity.villager.no", 0.8f, 1.0f);
    }

    static void coinSound(SkyblockPlayer player) {
        play(player, "block.note_block.pling", 1.0f, 1.3f);
    }
}
