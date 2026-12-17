package fun.ascent.skyblock.auction;

import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.text.Component;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

/** "Your Bids": active bids, won auctions to collect, and Claim All Items. */
final class AuctionBidsMenu {

    private static final int[] RESULT_SLOTS = {
            11, 12, 13, 14, 15, 16, 17,
            20, 21, 22, 23, 24, 25, 26,
            29, 30, 31, 32, 33, 34, 35,
            38, 39, 40, 41, 42, 43, 44
    };

    private AuctionBidsMenu() {
    }

    static void open(SkyblockPlayer player) {
        AuctionRegistry.claimPendingRefunds(player);
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, text("Your Bids"));
        ItemStack filler = AuctionUi.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) inv.setItemStack(i, filler);

        List<AuctionItem> entries = AuctionRegistry.getPlayerBids(player.getUuid());
        inv.setItemStack(4, AuctionUi.icon(Material.GOLDEN_CARROT, "<gold>Your Bids", List.of(
                "<gray>View your bids and collect",
                "<gray>auctions that you have won.",
                "",
                "<gray>Entries: <yellow>" + entries.size(),
                "<gray>Purse: <gold>" + AuctionRegistry.coins(player.getCoins()) + " coins"
        )));

        Map<Integer, String> slotToListing = new HashMap<>();
        for (int i = 0; i < RESULT_SLOTS.length && i < entries.size(); i++) {
            AuctionItem a = entries.get(i);
            int slot = RESULT_SLOTS[i];
            List<Component> extra = new ArrayList<>();
            if (a.status == AuctionItem.Status.SOLD) {
                extra.add(text("<gray>Status: <green>Ended!"));
                extra.add(text("<gray>You won this auction for <gold>" + AuctionRegistry.coins(a.soldPrice) + " coins<gray>."));
                extra.add(Component.empty());
                extra.add(text("<yellow>Click to collect your item!"));
            } else {
                extra.add(text("<gray>Status: <green>Highest Bidder"));
                extra.add(text("<gray>Your Bid: <gold>" + AuctionRegistry.coins(a.highestBid) + " coins"));
                extra.add(text("<gray>Ends in: <yellow>" + AuctionUi.timeLeft(a)));
                extra.add(Component.empty());
                extra.add(text("<yellow>Click to view!"));
            }
            inv.setItemStack(slot, AuctionUi.appendLore(AuctionUi.baseDisplay(a), extra));
            slotToListing.put(slot, a.id);
        }

        boolean hasWonUnclaimed = entries.stream()
                .anyMatch(a -> a.status == AuctionItem.Status.SOLD && !a.buyerClaimed);
        inv.setItemStack(45, AuctionUi.icon(Material.CHEST, "<green>Claim All Items", List.of(
                "<gray>Collect all ended auctions you won.",
                "",
                hasWonUnclaimed ? "<yellow>Click to collect!" : "<gray>Nothing to collect."
        )));
        inv.setItemStack(49, AuctionUi.icon(Material.ARROW, "<green>Go Back", List.of("<gray>To Auction House")));
        inv.setItemStack(50, AuctionUi.icon(Material.GOLD_INGOT, "<gold>Claim Pending Refunds", List.of(
                "<gray>Outbid refunds are returned automatically.",
                "",
                "<gray>Pending refund: <gold>" + AuctionRegistry.coins(AuctionRegistry.getPendingRefund(player.getUuid())) + " coins"
        )));

        AuctionUi.bind(player, inv, (p, inventory, slot, click, top) -> {
            if (!top) return;
            String id = slotToListing.get(slot);
            if (id != null) {
                AuctionItem a = AuctionRegistry.getAuction(id);
                if (a == null) {
                    AuctionUi.errorSound(p);
                    open(p);
                    return;
                }
                if (a.status == AuctionItem.Status.SOLD) {
                    boolean ok = AuctionRegistry.claimSoldItem(p, id);
                    if (ok) AuctionUi.successSound(p);
                    else AuctionUi.errorSound(p);
                    open(p);
                } else {
                    AuctionUi.clickSound(p);
                    AuctionViewMenu.open(p, id, AuctionUi.BackTarget.BIDS);
                }
                return;
            }
            switch (slot) {
                case 45 -> {
                    int claimed = AuctionRegistry.claimAllItems(p);
                    if (claimed > 0) AuctionUi.successSound(p);
                    else AuctionUi.errorSound(p);
                    open(p);
                }
                case 50 -> {
                    double refunded = AuctionRegistry.claimPendingRefunds(p);
                    if (refunded > 0) AuctionUi.coinSound(p);
                    else {
                        p.sendMessage(text("<gray>You have no pending refunds."));
                        AuctionUi.errorSound(p);
                    }
                    open(p);
                }
                case 49 -> {
                    AuctionUi.clickSound(p);
                    AuctionMainMenu.open(p);
                }
                default -> {
                }
            }
        });
    }
}
