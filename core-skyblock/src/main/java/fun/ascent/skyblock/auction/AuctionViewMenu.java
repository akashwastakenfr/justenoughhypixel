package fun.ascent.skyblock.auction;

import fun.ascent.skyblock.menus.gui.banker.BankSignGUI;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.text.Component;
import net.minestom.server.MinecraftServer;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static fun.ascent.common.StringUtility.text;

/**
 * Auction detail view: Submit Bid / Bid Amount / Bid History, BIN purchase with
 * Confirm Purchase screen, collect item, claim coins, reclaim expired item and
 * cancel own unbid auction.
 */
final class AuctionViewMenu {

    private static final Map<UUID, ViewState> STATES = new ConcurrentHashMap<>();

    private static final class ViewState {
        final String listingId;
        final AuctionUi.BackTarget back;
        boolean confirmBuy;

        ViewState(String listingId, AuctionUi.BackTarget back) {
            this.listingId = listingId;
            this.back = back;
        }
    }

    private AuctionViewMenu() {
    }

    static void clearState(UUID uuid) {
        if (uuid != null) STATES.remove(uuid);
    }

    static void open(SkyblockPlayer player, String listingId, AuctionUi.BackTarget back) {
        ViewState state = new ViewState(listingId, back == null ? AuctionUi.BackTarget.BROWSE : back);
        STATES.put(player.getUuid(), state);
        open(player, state);
    }

    private static void open(SkyblockPlayer player, ViewState state) {
        AuctionItem a = AuctionRegistry.getAuction(state.listingId);
        if (a == null) {
            player.sendMessage(text("<red>This auction no longer exists!"));
            AuctionUi.errorSound(player);
            goBack(player, state.back);
            return;
        }
        if (state.confirmBuy && a.status == AuctionItem.Status.ACTIVE && a.bin) {
            renderConfirmBuy(player, state, a);
        } else {
            state.confirmBuy = false;
            renderView(player, state, a);
        }
    }

    private static void goBack(SkyblockPlayer player, AuctionUi.BackTarget back) {
        if (back == AuctionUi.BackTarget.BIDS) AuctionBidsMenu.open(player);
        else if (back == AuctionUi.BackTarget.MANAGE) AuctionManageMenu.open(player);
        else if (back == AuctionUi.BackTarget.MAIN) AuctionMainMenu.open(player);
        else AuctionBrowserMenu.open(player);
    }

    private static List<Component> viewLore(AuctionItem a, SkyblockPlayer viewer) {
        List<Component> extra = new ArrayList<>();
        extra.add(text("<gray>Seller: <white>" + AuctionRegistry.escape(a.sellerName)));
        if (a.bin) {
            extra.add(text("<gray>Price: <gold>" + AuctionRegistry.coins(a.price) + " coins"));
            extra.add(text("<gray>Type: <aqua>Buy It Now (BIN)"));
        } else {
            if (a.highestBidder != null) {
                extra.add(text("<gray>Top Bid: <gold>" + AuctionRegistry.coins(a.highestBid) + " coins <gray>(<white>"
                        + a.bids.size() + " bid" + (a.bids.size() == 1 ? "" : "s") + "<gray>)"));
            } else {
                extra.add(text("<gray>Top Bid: <gold>None"));
            }
            extra.add(text("<gray>Starting Bid: <gold>" + AuctionRegistry.coins(a.price) + " coins"));
        }
        if (a.status == AuctionItem.Status.ACTIVE) {
            extra.add(text("<gray>Ends in: <yellow>" + AuctionUi.timeLeft(a)));
        } else if (a.status == AuctionItem.Status.SOLD) {
            extra.add(text("<gray>Status: <green>Sold!"));
        } else {
            extra.add(text("<gray>Status: <red>" + (a.status == AuctionItem.Status.CANCELLED ? "Cancelled" : "Ended")));
        }
        if (viewer != null && viewer.getUuid().equals(a.highestBidder) && a.status == AuctionItem.Status.ACTIVE) {
            extra.add(text("<green>You are the highest bidder!"));
        }
        extra.add(Component.empty());
        extra.add(text("<yellow>"));
        return extra;
    }

    private static void renderView(SkyblockPlayer player, ViewState state, AuctionItem a) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, text(a.bin ? "BIN Auction View" : "Auction View"));
        ItemStack filler = AuctionUi.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) inv.setItemStack(i, filler);

        List<Component> lore = viewLore(a, player);
        lore.remove(lore.size() - 1);
        inv.setItemStack(13, AuctionUi.appendLore(AuctionUi.baseDisplay(a), lore));

        boolean seller = player.getUuid().equals(a.sellerUUID);
        boolean isTopBidder = player.getUuid().equals(a.highestBidder);
        boolean isBuyer = player.getUuid().equals(a.buyerUUID);
        long now = System.currentTimeMillis();

        // Left primary action (slot 29)
        if (a.status == AuctionItem.Status.ACTIVE && now < a.endTime) {
            if (a.bin) {
                if (seller) {
                    inv.setItemStack(29, AuctionUi.icon(Material.POISONOUS_POTATO, "<red>This is your auction", List.of(
                            "<gray>You cannot buy your own auction.")));
                } else if (player.getCoins() + 1e-6 < a.price) {
                    inv.setItemStack(29, AuctionUi.icon(Material.POISONOUS_POTATO, "<red>Not enough coins!", List.of(
                            "<gray>Price: <gold>" + AuctionRegistry.coins(a.price) + " coins",
                            "<gray>Your purse: <gold>" + AuctionRegistry.coins(player.getCoins()) + " coins")));
                } else {
                    inv.setItemStack(29, AuctionUi.icon(Material.GOLD_INGOT, "<gold>Buy Item Right Now", List.of(
                            "<gray>Price: <gold>" + AuctionRegistry.coins(a.price) + " coins",
                            "",
                            "<yellow>Click to purchase!")));
                }
            } else {
                double minBid = a.minimumNextBid();
                double required = isTopBidder ? Math.max(0, minBid - a.highestBid) : minBid;
                if (seller) {
                    inv.setItemStack(29, AuctionUi.icon(Material.POISONOUS_POTATO, "<red>This is your auction", List.of(
                            "<gray>You cannot bid on your own auction.")));
                } else if (player.getCoins() + 1e-6 < required) {
                    inv.setItemStack(29, AuctionUi.icon(Material.POISONOUS_POTATO, "<red>Not enough coins!", List.of(
                            "<gray>Minimum bid: <gold>" + AuctionRegistry.coins(minBid) + " coins",
                            "<gray>Your purse: <gold>" + AuctionRegistry.coins(player.getCoins()) + " coins")));
                } else {
                    List<String> submitLore = new ArrayList<>();
                    submitLore.add("<gray>Current top bid: " + (a.highestBidder != null
                            ? "<gold>" + AuctionRegistry.coins(a.highestBid) + " coins" : "<gold>None"));
                    submitLore.add("<gray>Minimum bid: <gold>" + AuctionRegistry.coins(minBid) + " coins");
                    if (isTopBidder) {
                        submitLore.add("<gray>Additional cost to raise: <gold>" + AuctionRegistry.coins(required) + " coins");
                    }
                    submitLore.add("");
                    submitLore.add("<yellow>Click to submit bid!");
                    inv.setItemStack(29, AuctionUi.icon(Material.GOLD_NUGGET, "<gold>Submit Bid", submitLore));
                }
                inv.setItemStack(31, AuctionUi.icon(Material.GOLD_INGOT, "<gold>Bid Amount", List.of(
                        "<gray>Place a custom bid on this auction.",
                        "",
                        "<gray>Minimum bid: <gold>" + AuctionRegistry.coins(minBid) + " coins",
                        "",
                        "<yellow>Click to enter an amount!")));
            }
        } else if (a.status == AuctionItem.Status.SOLD) {
            if (isBuyer && !a.buyerClaimed) {
                inv.setItemStack(29, AuctionUi.icon(Material.CHEST, "<green>Collect Auction", List.of(
                        "<gray>You won this auction for <gold>" + AuctionRegistry.coins(a.soldPrice) + " coins<gray>.",
                        "",
                        "<yellow>Click to collect your item!")));
            } else if (seller && !a.sellerClaimed) {
                inv.setItemStack(29, AuctionUi.icon(Material.GOLD_INGOT, "<gold>Claim Coins", List.of(
                        "<gray>You will receive: <gold>" + AuctionRegistry.coins(AuctionRegistry.netProceeds(a.soldPrice)) + " coins",
                        "",
                        "<yellow>Click to claim your coins!")));
            } else {
                inv.setItemStack(29, AuctionUi.icon(Material.POISONOUS_POTATO, "<red>Auction Ended", List.of(
                        "<gray>This auction has already ended.")));
            }
        } else {
            if (seller && !a.itemClaimed && (a.status == AuctionItem.Status.EXPIRED || a.status == AuctionItem.Status.CANCELLED)) {
                inv.setItemStack(29, AuctionUi.icon(Material.CHEST, "<green>Reclaim Item", List.of(
                        "<gray>This item did not sell.",
                        "",
                        "<yellow>Click to reclaim your item!")));
            } else {
                inv.setItemStack(29, AuctionUi.icon(Material.POISONOUS_POTATO, "<red>Auction Ended", List.of(
                        "<gray>This auction is no longer active.")));
            }
        }

        // Right secondary action (slot 33): cancel own unbid auction OR bid history
        boolean canCancel = seller && a.status == AuctionItem.Status.ACTIVE && now < a.endTime && a.highestBidder == null;
        if (canCancel) {
            inv.setItemStack(33, AuctionUi.icon(Material.BARRIER, "<red>Cancel Auction", List.of(
                    "<gray>Cancel this auction and reclaim your item.",
                    "<dark_gray>Listing fees are not refunded.",
                    "",
                    "<yellow>Click to cancel!")));
        } else {
            List<String> historyLore = new ArrayList<>();
            List<AuctionItem.BidRecord> bids = a.bids;
            if (bids.isEmpty()) {
                historyLore.add("<gray>No bids have been placed yet.");
            } else {
                historyLore.add("<gray>Recent bids:");
                int from = Math.max(0, bids.size() - 8);
                for (int i = bids.size() - 1; i >= from; i--) {
                    AuctionItem.BidRecord b = bids.get(i);
                    historyLore.add("<gray>- <white>" + AuctionRegistry.escape(b.bidderName) + "<gray>: <gold>"
                            + AuctionRegistry.coins(b.amount) + " coins");
                }
            }
            inv.setItemStack(33, AuctionUi.icon(Material.MAP, "<gold>Bid History", historyLore));
        }

        inv.setItemStack(49, AuctionUi.icon(Material.ARROW, "<green>Go Back", List.of("<gray>Return to the previous menu")));

        AuctionUi.bind(player, inv, (p, inventory, slot, click, top) -> {
            if (!top) return;
            if (slot == 49) {
                AuctionUi.clickSound(p);
                goBack(p, state.back);
                return;
            }
            if (slot == 29) {
                handlePrimaryClick(p, state, a, seller, isTopBidder);
                return;
            }
            if (slot == 31 && a.status == AuctionItem.Status.ACTIVE && !a.bin && !seller) {
                openBidSign(p, state);
                return;
            }
            if (slot == 33 && canCancel) {
                boolean ok = AuctionRegistry.cancelAuction(p, a.id);
                if (ok) {
                    AuctionUi.successSound(p);
                    AuctionManageMenu.open(p);
                } else {
                    AuctionUi.errorSound(p);
                    open(p, state);
                }
            }
        }, () -> STATES.remove(player.getUuid(), state));
    }

    private static void handlePrimaryClick(SkyblockPlayer player, ViewState state, AuctionItem a,
                                            boolean seller, boolean isTopBidder) {
        long now = System.currentTimeMillis();
        if (a.status == AuctionItem.Status.ACTIVE && now < a.endTime) {
            if (a.bin) {
                if (seller) {
                    AuctionUi.errorSound(player);
                    player.sendMessage(text("<red>You cannot buy your own auction!"));
                    return;
                }
                if (player.getCoins() + 1e-6 < a.price) {
                    AuctionUi.errorSound(player);
                    player.sendMessage(text("<red>You don't have enough coins!"));
                    return;
                }
                state.confirmBuy = true;
                AuctionUi.clickSound(player);
                open(player, state);
            } else {
                if (seller) {
                    AuctionUi.errorSound(player);
                    player.sendMessage(text("<red>You cannot bid on your own auction!"));
                    return;
                }
                double minBid = a.minimumNextBid();
                boolean ok = AuctionRegistry.placeBid(player, a.id, minBid);
                if (ok) AuctionUi.successSound(player);
                else AuctionUi.errorSound(player);
                open(player, state);
            }
            return;
        }
        if (a.status == AuctionItem.Status.SOLD) {
            if (player.getUuid().equals(a.buyerUUID) && !a.buyerClaimed) {
                boolean ok = AuctionRegistry.claimSoldItem(player, a.id);
                if (ok) AuctionUi.successSound(player);
                else AuctionUi.errorSound(player);
                open(player, state);
            } else if (seller && !a.sellerClaimed) {
                boolean ok = AuctionRegistry.claimSaleProceeds(player, a.id);
                if (ok) AuctionUi.coinSound(player);
                else AuctionUi.errorSound(player);
                open(player, state);
            } else {
                AuctionUi.errorSound(player);
            }
            return;
        }
        if (seller && !a.itemClaimed) {
            boolean ok = AuctionRegistry.claimExpiredItem(player, a.id);
            if (ok) AuctionUi.successSound(player);
            else AuctionUi.errorSound(player);
            open(player, state);
        } else {
            AuctionUi.errorSound(player);
        }
    }

    private static void renderConfirmBuy(SkyblockPlayer player, ViewState state, AuctionItem a) {
        Inventory inv = new Inventory(InventoryType.CHEST_4_ROW, text("Confirm Purchase"));
        ItemStack filler = AuctionUi.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 1; i < 36; i++) inv.setItemStack(i, filler);

        inv.setItemStack(11, AuctionUi.icon(Material.LIME_TERRACOTTA, "<green>Confirm Purchase", List.of(
                "<gray>Buy <yellow>" + AuctionRegistry.itemLabel(a) + "<gray> for <gold>"
                        + AuctionRegistry.coins(a.price) + " coins<gray>?",
                "",
                "<yellow>Click to confirm!"
        )));
        inv.setItemStack(13, AuctionUi.appendLore(AuctionUi.baseDisplay(a), AuctionUi.lines(
                "",
                "<gray>Price: <gold>" + AuctionRegistry.coins(a.price) + " coins",
                "<gray>Seller: <white>" + AuctionRegistry.escape(a.sellerName)
        )));
        inv.setItemStack(15, AuctionUi.icon(Material.RED_TERRACOTTA, "<red>Cancel", List.of(
                "<gray>Go back to the auction."
        )));

        AuctionUi.bind(player, inv, (p, inventory, slot, click, top) -> {
            if (!top) return;
            if (slot == 11) {
                boolean ok = AuctionRegistry.buyBin(p, a.id);
                if (ok) {
                    AuctionUi.successSound(p);
                    AuctionBidsMenu.open(p);
                } else {
                    AuctionUi.errorSound(p);
                    state.confirmBuy = false;
                    open(p, state);
                }
            } else if (slot == 15) {
                AuctionUi.clickSound(p);
                state.confirmBuy = false;
                open(p, state);
            }
        }, () -> STATES.remove(player.getUuid(), state));
    }

    private static void openBidSign(SkyblockPlayer player, ViewState state) {
        AuctionItem a = AuctionRegistry.getAuction(state.listingId);
        if (a == null) {
            player.sendMessage(text("<red>This auction no longer exists!"));
            AuctionUi.errorSound(player);
            return;
        }
        AuctionUi.closeForSign(player);
        BankSignGUI.open(player, new String[]{"Enter bid amount", "in coins below:"}).thenAccept(raw ->
                MinecraftServer.getSchedulerManager().scheduleNextTick(() -> {
                    if (!player.isOnline()) return;
                    double parsed = AuctionCreateMenu.parseCoins(raw);
                    if (parsed <= 0) {
                        player.sendMessage(text("<red>Invalid bid amount! Enter a positive number of coins."));
                        AuctionUi.errorSound(player);
                    } else {
                        boolean ok = AuctionRegistry.placeBid(player, state.listingId, parsed);
                        if (ok) AuctionUi.successSound(player);
                        else AuctionUi.errorSound(player);
                    }
                    state.confirmBuy = false;
                    open(player, state);
                }));
    }
}
