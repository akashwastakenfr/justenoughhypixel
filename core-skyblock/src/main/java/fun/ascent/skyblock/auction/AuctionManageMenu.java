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

/** "My Auctions" / Manage Auctions: active listings, sold proceeds, expired reclaims, Claim All, Create shortcut. */
final class AuctionManageMenu {

    private static final int[] RESULT_SLOTS = {
            11, 12, 13, 14, 15, 16, 17,
            20, 21, 22, 23, 24, 25, 26,
            29, 30, 31, 32, 33, 34, 35,
            38, 39, 40, 41, 42, 43, 44
    };

    private AuctionManageMenu() {
    }

    static void open(SkyblockPlayer player) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, text("Manage Auctions"));
        ItemStack filler = AuctionUi.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) inv.setItemStack(i, filler);

        List<AuctionItem> entries = AuctionRegistry.getMyListings(player.getUuid());
        long activeCount = entries.stream().filter(a -> a.status == AuctionItem.Status.ACTIVE).count();
        long claimCount = entries.stream().filter(a ->
                (a.status == AuctionItem.Status.SOLD && !a.sellerClaimed)
                        || ((a.status == AuctionItem.Status.EXPIRED || a.status == AuctionItem.Status.CANCELLED) && !a.itemClaimed)).count();

        inv.setItemStack(4, AuctionUi.icon(Material.GOLDEN_HORSE_ARMOR, "<gold>Manage Auctions", List.of(
                "<gray>View and manage your auctions.",
                "",
                "<gray>Active listings: <green>" + activeCount,
                "<gray>Pending claims: <yellow>" + claimCount,
                "<gray>Listing limit: <yellow>" + entries.size() + "/" + AuctionRegistry.MAX_ACTIVE_LISTINGS
        )));

        Map<Integer, String> slotToListing = new HashMap<>();
        for (int i = 0; i < RESULT_SLOTS.length && i < entries.size(); i++) {
            AuctionItem a = entries.get(i);
            int slot = RESULT_SLOTS[i];
            List<Component> extra = new ArrayList<>();
            if (a.status == AuctionItem.Status.ACTIVE) {
                extra.add(text("<gray>Status: <green>Active"));
                extra.add(text("<gray>Type: <aqua>" + (a.bin ? "Buy It Now (BIN)" : "Timed Auction")));
                if (a.bin) {
                    extra.add(text("<gray>Price: <gold>" + AuctionRegistry.coins(a.price) + " coins"));
                } else if (a.highestBidder != null) {
                    extra.add(text("<gray>Top Bid: <gold>" + AuctionRegistry.coins(a.highestBid) + " coins <gray>by <white>"
                            + AuctionRegistry.escape(a.highestBidderName)));
                } else {
                    extra.add(text("<gray>Starting Bid: <gold>" + AuctionRegistry.coins(a.price) + " coins"));
                    extra.add(text("<gray>Top Bid: <gold>None"));
                }
                extra.add(text("<gray>Ends in: <yellow>" + AuctionUi.timeLeft(a)));
                extra.add(Component.empty());
                extra.add(text("<yellow>Click to view!"));
                if (!a.hasBids()) extra.add(text("<dark_gray>No bids yet - cancel in the view."));
            } else if (a.status == AuctionItem.Status.SOLD) {
                double tax = AuctionRegistry.calculateSaleTax(a.soldPrice);
                extra.add(text("<gray>Status: <green>Sold!"));
                extra.add(text("<gray>Buyer: <white>" + AuctionRegistry.escape(a.buyerName)));
                extra.add(text("<gray>Sold for: <gold>" + AuctionRegistry.coins(a.soldPrice) + " coins"));
                if (tax > 0) extra.add(text("<gray>Tax: <red>" + AuctionRegistry.coins(tax) + " coins"));
                extra.add(text("<gray>You receive: <gold>" + AuctionRegistry.coins(AuctionRegistry.netProceeds(a.soldPrice)) + " coins"));
                extra.add(Component.empty());
                extra.add(text("<yellow>Click to claim coins!"));
            } else {
                extra.add(text("<gray>Status: <red>" + (a.status == AuctionItem.Status.CANCELLED ? "Cancelled" : "Ended")));
                extra.add(text("<gray>This item was not sold."));
                extra.add(Component.empty());
                extra.add(text("<yellow>Click to reclaim item!"));
            }
            inv.setItemStack(slot, AuctionUi.appendLore(AuctionUi.baseDisplay(a), extra));
            slotToListing.put(slot, a.id);
        }

        inv.setItemStack(45, AuctionUi.icon(Material.CHEST, "<green>Claim All", List.of(
                "<gray>Collect all pending coins and items.",
                "",
                claimCount > 0 ? "<yellow>Click to claim everything!" : "<gray>Nothing to claim."
        )));
        inv.setItemStack(48, AuctionUi.icon(Material.GOLDEN_HORSE_ARMOR, "<green>Create New Auction", List.of(
                "<gray>Put a new item up for auction.",
                "",
                "<yellow>Click to create!"
        )));
        inv.setItemStack(49, AuctionUi.icon(Material.ARROW, "<green>Go Back", List.of("<gray>To Auction House")));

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
                    boolean ok = AuctionRegistry.claimSaleProceeds(p, id);
                    if (ok) AuctionUi.coinSound(p);
                    else AuctionUi.errorSound(p);
                    open(p);
                } else if (a.status == AuctionItem.Status.EXPIRED || a.status == AuctionItem.Status.CANCELLED) {
                    boolean ok = AuctionRegistry.claimExpiredItem(p, id);
                    if (ok) AuctionUi.successSound(p);
                    else AuctionUi.errorSound(p);
                    open(p);
                } else {
                    AuctionUi.clickSound(p);
                    AuctionViewMenu.open(p, id, AuctionUi.BackTarget.MANAGE);
                }
                return;
            }
            switch (slot) {
                case 45 -> {
                    int claimed = AuctionRegistry.claimAllSeller(p);
                    if (claimed > 0) AuctionUi.coinSound(p);
                    else AuctionUi.errorSound(p);
                    open(p);
                }
                case 48 -> {
                    AuctionUi.clickSound(p);
                    AuctionCreateMenu.open(p);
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
