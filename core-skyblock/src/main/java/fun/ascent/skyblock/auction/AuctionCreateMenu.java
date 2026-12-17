package fun.ascent.skyblock.auction;

import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.menus.gui.banker.BankSignGUI;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.MinecraftServer;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static fun.ascent.common.StringUtility.text;

/**
 * Hypixel-style Create Auction / Create BIN Auction GUI. The selected item
 * stays in the player's inventory (only referenced by slot) until the listing
 * is confirmed, so closing the menu can never eat or duplicate items.
 */
final class AuctionCreateMenu {

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private static final class Session {
        int selectedSlot = -1;
        ItemStack selectedSnapshot = ItemStack.AIR;
        double price = 0;
        long durationMs = AuctionRegistry.DURATIONS[1];
        boolean bin = false;
        Inventory inventory;
    }

    private AuctionCreateMenu() {
    }

    static void clearSession(UUID uuid) {
        if (uuid != null) SESSIONS.remove(uuid);
    }

    static void open(SkyblockPlayer player) {
        Session session = SESSIONS.computeIfAbsent(player.getUuid(), k -> new Session());
        open(player, session);
    }

    private static void open(SkyblockPlayer player, Session session) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, text(session.bin ? "Create BIN Auction" : "Create Auction"));
        session.inventory = inv;
        ItemStack filler = AuctionUi.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) inv.setItemStack(i, filler);

        boolean hasSelection = session.selectedSlot >= 0 && session.selectedSnapshot != null && !session.selectedSnapshot.isAir();

        // Selected item preview (slot 13)
        if (hasSelection) {
            inv.setItemStack(13, AuctionUi.appendLore(session.selectedSnapshot, AuctionUi.lines(
                    "",
                    "<gray>This item will be listed on the",
                    "<gray>Auction House.",
                    "",
                    "<yellow>Click to remove selection!"
            )));
        } else {
            inv.setItemStack(13, AuctionUi.icon(Material.PAPER, "<gray>Select an item from your inventory", List.of(
                    "<gray>Click an item in your inventory below",
                    "<gray>to put it up for auction.",
                    "",
                    "<dark_gray>Only Skyblock items can be auctioned."
            )));
        }

        // Price button (slot 31)
        String priceText = session.price > 0 ? "<gold>" + AuctionRegistry.coins(session.price) + " coins" : "<red>Not set";
        inv.setItemStack(31, AuctionUi.icon(Material.POWERED_RAIL,
                (session.bin ? "<gold>Buy It Now Price: " : "<gold>Starting Bid: ") + priceText,
                List.of(
                        session.bin ? "<gray>Set the price buyers pay instantly." : "<gray>Set the minimum bid for your auction.",
                        "",
                        session.price > 0 ? "<gray>Current price: <gold>" + AuctionRegistry.coins(session.price) + " coins"
                                : "<gray>No price set yet!",
                        "",
                        "<yellow>Click to enter a price!"
                )));

        // Duration button (slot 33)
        List<String> durationLore = new java.util.ArrayList<>();
        durationLore.add("<gray>How long your auction will last.");
        durationLore.add("");
        for (long d : AuctionRegistry.DURATIONS) {
            durationLore.add((d == session.durationMs ? "<green>▶ " : "<gray>  ") + durationLabel(d));
        }
        durationLore.add("");
        durationLore.add("<yellow>Left-click to cycle forward!");
        durationLore.add("<yellow>Right-click to cycle backward!");
        inv.setItemStack(33, AuctionUi.icon(Material.CLOCK, "<gold>Duration: <yellow>" + durationLabel(session.durationMs), durationLore));

        // Confirm button (slot 45)
        double fee = session.price > 0 ? AuctionRegistry.calculateListingFee(session.price, session.bin, session.durationMs) : 0;
        double potentialNet = session.price > 0 ? AuctionRegistry.netProceeds(session.price) : 0;
        inv.setItemStack(45, AuctionUi.icon(Material.LIME_TERRACOTTA,
                session.bin ? "<green>Create BIN Auction" : "<green>Create Auction",
                List.of(
                        hasSelection ? "<gray>Item: " + itemPreviewLabel(session.selectedSnapshot) : "<red>No item selected!",
                        "<gray>Price: " + (session.price > 0 ? "<gold>" + AuctionRegistry.coins(session.price) + " coins" : "<red>Not set"),
                        "<gray>Duration: <yellow>" + durationLabel(session.durationMs),
                        "",
                        "<gray>Listing fee: " + (session.price > 0 ? "<gold>" + AuctionRegistry.coins(fee) + " coins" : "<gray>Set a price"),
                        "<gray>You receive on sale: " + (session.price > 0 ? "<gold>" + AuctionRegistry.coins(potentialNet) + " coins" : "<gray>-"),
                        "<dark_gray>Tax applies above 1,000,000 coins.",
                        "",
                        "<yellow>Click to confirm!"
                )));

        // Go back (slot 48)
        inv.setItemStack(48, AuctionUi.icon(Material.ARROW, "<green>Go Back", List.of("<gray>To Auction House")));

        // Switch mode (slot 49)
        inv.setItemStack(49, AuctionUi.icon(session.bin ? Material.GOLD_BLOCK : Material.GOLD_INGOT,
                "<gold>Switch to <yellow>" + (session.bin ? "Auction" : "BIN"),
                List.of(
                        "<gray>Current mode: <yellow>" + (session.bin ? "Buy It Now (BIN)" : "Timed Auction"),
                        "",
                        session.bin ? "<gray>Players bid over time; highest bidder wins." : "<gray>Buyers can purchase your item instantly.",
                        "",
                        "<yellow>Click to switch!"
                )));

        // Purse info (slot 50)
        inv.setItemStack(50, AuctionUi.icon(Material.SUNFLOWER, "<gold>Purse: <yellow>" + AuctionRegistry.coins(player.getCoins()) + " coins", List.of(
                "<gray>Listing fees are paid from your purse",
                "<gray>when you create the auction."
        )));

        AuctionUi.bind(player, inv, (p, inventory, slot, click, top) -> {
            if (!top) {
                handleInventoryClick(p, session, slot, click);
                return;
            }
            switch (slot) {
                case 13 -> {
                    if (hasSelection) {
                        session.selectedSlot = -1;
                        session.selectedSnapshot = ItemStack.AIR;
                        AuctionUi.clickSound(p);
                        open(p, session);
                    }
                }
                case 31 -> openPriceSign(p, session);
                case 33 -> {
                    int index = 0;
                    for (int i = 0; i < AuctionRegistry.DURATIONS.length; i++) {
                        if (AuctionRegistry.DURATIONS[i] == session.durationMs) {
                            index = i;
                            break;
                        }
                    }
                    if (click instanceof Click.Right) {
                        index = (index - 1 + AuctionRegistry.DURATIONS.length) % AuctionRegistry.DURATIONS.length;
                    } else {
                        index = (index + 1) % AuctionRegistry.DURATIONS.length;
                    }
                    session.durationMs = AuctionRegistry.DURATIONS[index];
                    AuctionUi.clickSound(p);
                    open(p, session);
                }
                case 45 -> {
                    if (session.selectedSlot < 0) {
                        p.sendMessage(text("<red>Select an item from your inventory first!"));
                        AuctionUi.errorSound(p);
                        return;
                    }
                    boolean success = AuctionRegistry.createAuction(p, session.selectedSlot, session.selectedSnapshot,
                            session.price, session.durationMs, session.bin);
                    if (success) {
                        AuctionUi.successSound(p);
                        SESSIONS.remove(p.getUuid());
                        AuctionMainMenu.open(p);
                    } else {
                        AuctionUi.errorSound(p);
                        if (!selectionStillPresent(p, session)) {
                            session.selectedSlot = -1;
                            session.selectedSnapshot = ItemStack.AIR;
                        }
                        open(p, session);
                    }
                }
                case 48 -> {
                    AuctionUi.clickSound(p);
                    SESSIONS.remove(p.getUuid());
                    AuctionMainMenu.open(p);
                }
                case 49 -> {
                    session.bin = !session.bin;
                    AuctionUi.clickSound(p);
                    open(p, session);
                }
                default -> {
                }
            }
        }, () -> SESSIONS.remove(player.getUuid()));
    }

    private static void handleInventoryClick(SkyblockPlayer player, Session session, int slot, Click click) {
        if (click instanceof Click.Drag || slot < 0 || slot >= 36) return;
        ItemStack stack = player.getInventory().getItemStack(slot);
        if (session.selectedSlot == slot) {
            session.selectedSlot = -1;
            session.selectedSnapshot = ItemStack.AIR;
            AuctionUi.clickSound(player);
            open(player, session);
            return;
        }
        if (stack == null || stack.isAir()) return;
        if (SkyblockItem.fromStack(stack) == null) {
            player.sendMessage(text("<red>You can only auction Skyblock items!"));
            AuctionUi.errorSound(player);
            return;
        }
        session.selectedSlot = slot;
        session.selectedSnapshot = stack;
        AuctionUi.clickSound(player);
        open(player, session);
    }

    private static boolean selectionStillPresent(SkyblockPlayer player, Session session) {
        if (session.selectedSlot < 0 || session.selectedSlot >= 36) return false;
        ItemStack current = player.getInventory().getItemStack(session.selectedSlot);
        ItemStack snap = session.selectedSnapshot;
        if (current == null || snap == null || current.isAir() || snap.isAir()) return false;
        return current.amount() == snap.amount() && current.isSimilar(snap)
                && Objects.equals(ItemNBT.getUuid(current), ItemNBT.getUuid(snap));
    }

    private static String itemPreviewLabel(ItemStack stack) {
        if (stack == null || stack.isAir()) return "<gray>None";
        SkyblockItem item = SkyblockItem.fromStack(stack);
        String name = AuctionRegistry.plainName(stack, item);
        String color = item != null && item.getRarity() != null ? item.getRarity().getRarityColor() : "<white>";
        String amount = stack.amount() > 1 ? " <white>x" + stack.amount() : "";
        return color + AuctionRegistry.escape(name) + amount;
    }

    static String durationLabel(long durationMs) {
        long hours = Math.max(1, durationMs / AuctionRegistry.HOUR_MS);
        if (hours == 24) return "24 Hours";
        if (hours == 48) return "2 Days";
        return hours + (hours == 1 ? " Hour" : " Hours");
    }

    private static void openPriceSign(SkyblockPlayer player, Session session) {
        AuctionUi.closeForSign(player);
        BankSignGUI.open(player, new String[]{
                session.bin ? "Enter BIN price" : "Enter starting bid",
                "in coins below:"
        }).thenAccept(raw -> MinecraftServer.getSchedulerManager().scheduleNextTick(() -> {
            if (!player.isOnline()) return;
            double parsed = parseCoins(raw);
            if (parsed <= 0) {
                player.sendMessage(text("<red>Invalid price! Enter a positive number of coins."));
                AuctionUi.errorSound(player);
            } else {
                session.price = parsed;
                player.sendMessage(text("<green>Price set to <gold>" + AuctionRegistry.coins(parsed) + " coins<green>!"));
                AuctionUi.successSound(player);
            }
            open(player, session);
        }));
    }

    /** Parses whole coin amounts, supporting suffixes k/m/b. Returns -1 when invalid. */
    static double parseCoins(String raw) {
        if (raw == null) return -1;
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT).replace(",", "").replace("_", "").replace(" ", "");
        if (s.isEmpty()) return -1;
        double multiplier = 1;
        char last = s.charAt(s.length() - 1);
        if (last == 'k' || last == 'm' || last == 'b') {
            multiplier = last == 'k' ? 1_000.0 : last == 'm' ? 1_000_000.0 : 1_000_000_000.0;
            s = s.substring(0, s.length() - 1);
        }
        if (s.isEmpty()) return -1;
        try {
            double value = Double.parseDouble(s) * multiplier;
            if (!Double.isFinite(value)) return -1;
            double whole = Math.floor(value + 1e-9);
            if (whole < 1 || whole > AuctionRegistry.MAX_PRICE) return -1;
            return whole;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
