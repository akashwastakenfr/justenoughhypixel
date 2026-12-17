package fun.ascent.skyblock.auction;

import fun.ascent.skyblock.auction.vars.AuctionCategory;
import net.minestom.server.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One Auction House listing. Mutable state is only touched inside
 * {@link AuctionRegistry}'s lock; UI code treats instances as read-only.
 */
public class AuctionItem {

    public enum Status {
        ACTIVE,
        SOLD,
        EXPIRED,
        CANCELLED
    }

    public static class BidRecord {
        public String bidderName;
        public double amount;
        public long time;

        public BidRecord() {
        }

        public BidRecord(String bidderName, double amount, long time) {
            this.bidderName = bidderName;
            this.amount = amount;
            this.time = time;
        }
    }

    public String id;
    /** Full item stack (NBT/components preserved). Set to null once physically delivered. */
    public ItemStack itemStack;
    public String itemId;
    public String itemName;
    public String rarity;
    public String searchName;

    public UUID sellerUUID;
    public String sellerName;
    public AuctionCategory category;

    /** True = Buy It Now listing, false = timed auction. */
    public boolean bin;
    /** Starting bid for auctions, or BIN price for BIN listings. */
    public double price;

    public double highestBid;
    public UUID highestBidder;
    public String highestBidderName;

    public long createdAt;
    public long endTime;

    public Status status = Status.ACTIVE;

    public UUID buyerUUID;
    public String buyerName;
    public double soldPrice;
    public long soldAt;
    public boolean sellerClaimed;
    public boolean buyerClaimed;
    public boolean itemClaimed;

    public final List<BidRecord> bids = new ArrayList<>();

    public boolean isActive(long now) {
        return status == Status.ACTIVE && now < endTime;
    }

    public boolean hasBids() {
        return highestBidder != null;
    }

    /** Current displayed price: top bid if present, otherwise starting price/BIN price. */
    public double currentPrice() {
        return highestBidder != null ? highestBid : price;
    }

    public double minimumNextBid() {
        if (highestBidder == null) return price;
        return Math.max(highestBid + 1.0, Math.ceil(highestBid * 1.025));
    }
}
