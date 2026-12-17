package fun.ascent.skyblock.auction;

import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.List;

import static fun.ascent.common.StringUtility.text;

/** Hypixel-style Auction House root menu opened by /ah. */
final class AuctionMainMenu {

    private AuctionMainMenu() {
    }

    static void open(SkyblockPlayer player) {
        AuctionRegistry.claimPendingRefunds(player);
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, text("Auction House"));
        ItemStack filler = AuctionUi.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) inv.setItemStack(i, filler);

        long active = AuctionRegistry.getMyListings(player.getUuid()).stream()
                .filter(a -> a.status == AuctionItem.Status.ACTIVE).count();
        long pendingClaims = AuctionRegistry.getMyListings(player.getUuid()).stream()
                .filter(a -> (a.status == AuctionItem.Status.SOLD && !a.sellerClaimed)
                        || ((a.status == AuctionItem.Status.EXPIRED || a.status == AuctionItem.Status.CANCELLED) && !a.itemClaimed))
                .count();
        int bidEntries = AuctionRegistry.getPlayerBids(player.getUuid()).size();

        inv.setItemStack(20, AuctionUi.icon(Material.GOLD_BLOCK, "<gold>Auctions Browser", List.of(
                "<gray>Browse and bid on auctions.",
                "",
                "<yellow>Click to browse!"
        )));

        inv.setItemStack(22, AuctionUi.icon(Material.GOLDEN_HORSE_ARMOR, "<gold>Create Auction", List.of(
                "<gray>List an item on the Auction House.",
                "<gray>Sell it to the highest bidder or",
                "<gray>set a Buy It Now price.",
                "",
                "<yellow>Click to create an auction!"
        )));

        inv.setItemStack(24, AuctionUi.icon(Material.CHEST, "<gold>My Auctions", List.of(
                "<gray>View and manage your auctions.",
                "",
                "<gray>Active listings: <green>" + active,
                "<gray>Pending claims: <yellow>" + pendingClaims,
                "",
                "<yellow>Click to manage!"
        )));

        inv.setItemStack(26, AuctionUi.icon(Material.GOLDEN_CARROT, "<gold>Your Bids", List.of(
                "<gray>View your bids and collect",
                "<gray>auctions that you have won.",
                "",
                "<gray>Active bids / items to collect: <green>" + bidEntries,
                "",
                "<yellow>Click to view!"
        )));

        inv.setItemStack(49, AuctionUi.icon(Material.BARRIER, "<red>Close", List.of()));

        AuctionUi.bind(player, inv, (p, inventory, slot, click, top) -> {
            if (!top) return;
            switch (slot) {
                case 20 -> {
                    AuctionUi.clickSound(p);
                    AuctionBrowserMenu.open(p);
                }
                case 22 -> {
                    AuctionUi.clickSound(p);
                    AuctionCreateMenu.open(p);
                }
                case 24 -> {
                    AuctionUi.clickSound(p);
                    AuctionManageMenu.open(p);
                }
                case 26 -> {
                    AuctionUi.clickSound(p);
                    AuctionBidsMenu.open(p);
                }
                case 49 -> p.closeInventory();
                default -> {
                }
            }
        });
    }
}
