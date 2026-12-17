package fun.ascent.skyblock.auction;

import fun.ascent.skyblock.auction.vars.AuctionCategory;
import net.minestom.server.item.ItemStack;
import net.minestom.server.network.NetworkBuffer;
import org.bson.Document;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/**
 * Lossless item-stack serialization (same network format used by saved player
 * inventories) plus BSON mapping for Auction House persistence.
 */
final class AuctionSerializer {

    private AuctionSerializer() {
    }

    static String encodeStack(ItemStack stack) {
        if (stack == null || stack.isAir()) return null;
        try {
            byte[] bytes = NetworkBuffer.makeArray(buffer -> buffer.write(ItemStack.NETWORK_TYPE, stack));
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            return null;
        }
    }

    static ItemStack decodeStack(String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            NetworkBuffer buffer = NetworkBuffer.wrap(bytes, 0, bytes.length);
            ItemStack stack = buffer.read(ItemStack.NETWORK_TYPE);
            return stack == null || stack.isAir() ? null : stack;
        } catch (Exception e) {
            return null;
        }
    }

    static Document toDocument(AuctionItem a) {
        Document doc = new Document();
        doc.put("id", a.id);
        doc.put("item", encodeStack(a.itemStack));
        doc.put("itemId", a.itemId);
        doc.put("itemName", a.itemName);
        doc.put("rarity", a.rarity);
        doc.put("searchName", a.searchName);
        doc.put("sellerUuid", a.sellerUUID != null ? a.sellerUUID.toString() : null);
        doc.put("sellerName", a.sellerName);
        doc.put("category", a.category != null ? a.category.name() : null);
        doc.put("bin", a.bin);
        doc.put("price", a.price);
        doc.put("highestBid", a.highestBid);
        doc.put("highestBidder", a.highestBidder != null ? a.highestBidder.toString() : null);
        doc.put("highestBidderName", a.highestBidderName);
        doc.put("createdAt", a.createdAt);
        doc.put("endTime", a.endTime);
        doc.put("status", a.status != null ? a.status.name() : AuctionItem.Status.ACTIVE.name());
        doc.put("buyerUuid", a.buyerUUID != null ? a.buyerUUID.toString() : null);
        doc.put("buyerName", a.buyerName);
        doc.put("soldPrice", a.soldPrice);
        doc.put("soldAt", a.soldAt);
        doc.put("sellerClaimed", a.sellerClaimed);
        doc.put("buyerClaimed", a.buyerClaimed);
        doc.put("itemClaimed", a.itemClaimed);
        List<Document> bids = new ArrayList<>();
        for (AuctionItem.BidRecord bid : a.bids) {
            Document b = new Document();
            b.put("bidderName", bid.bidderName);
            b.put("amount", bid.amount);
            b.put("time", bid.time);
            bids.add(b);
        }
        doc.put("bids", bids);
        return doc;
    }

    static AuctionItem fromDocument(Document doc) {
        if (doc == null) return null;
        try {
            AuctionItem a = new AuctionItem();
            a.id = str(doc, "id");
            if (a.id == null || a.id.isBlank()) return null;
            a.itemStack = decodeStack(str(doc, "item"));
            a.itemId = str(doc, "itemId");
            a.itemName = str(doc, "itemName");
            a.rarity = str(doc, "rarity");
            a.searchName = str(doc, "searchName");
            if (a.searchName == null) {
                a.searchName = ((a.itemName != null ? a.itemName : "") + " " + (a.itemId != null ? a.itemId : ""))
                        .toLowerCase(java.util.Locale.ROOT);
            }
            a.sellerUUID = uuid(str(doc, "sellerUuid"));
            a.sellerName = str(doc, "sellerName");
            a.category = category(str(doc, "category"));
            a.bin = bool(doc, "bin");
            a.price = num(doc, "price");
            a.highestBid = num(doc, "highestBid");
            a.highestBidder = uuid(str(doc, "highestBidder"));
            a.highestBidderName = str(doc, "highestBidderName");
            a.createdAt = lng(doc, "createdAt");
            a.endTime = lng(doc, "endTime");
            a.status = status(str(doc, "status"));
            a.buyerUUID = uuid(str(doc, "buyerUuid"));
            a.buyerName = str(doc, "buyerName");
            a.soldPrice = num(doc, "soldPrice");
            a.soldAt = lng(doc, "soldAt");
            a.sellerClaimed = bool(doc, "sellerClaimed");
            a.buyerClaimed = bool(doc, "buyerClaimed");
            a.itemClaimed = bool(doc, "itemClaimed");
            Object rawBids = doc.get("bids");
            if (rawBids instanceof List<?> list) {
                for (Object o : list) {
                    if (o instanceof Document b) {
                        AuctionItem.BidRecord rec = new AuctionItem.BidRecord();
                        rec.bidderName = str(b, "bidderName");
                        rec.amount = num(b, "amount");
                        rec.time = lng(b, "time");
                        a.bids.add(rec);
                    }
                }
            }
            if (a.sellerUUID == null) return null;
            return a;
        } catch (Exception e) {
            return null;
        }
    }

    private static String str(Document doc, String key) {
        Object v = doc.get(key);
        if (v == null) return null;
        return v instanceof String s ? s : String.valueOf(v);
    }

    private static boolean bool(Document doc, String key) {
        Object v = doc.get(key);
        return v instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(v));
    }

    private static double num(Document doc, String key) {
        Object v = doc.get(key);
        return v instanceof Number n ? n.doubleValue() : 0.0;
    }

    private static long lng(Document doc, String key) {
        Object v = doc.get(key);
        return v instanceof Number n ? n.longValue() : 0L;
    }

    private static UUID uuid(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static AuctionCategory category(String raw) {
        if (raw == null) return AuctionCategory.TOOLS_MISC;
        try {
            return AuctionCategory.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return AuctionCategory.TOOLS_MISC;
        }
    }

    private static AuctionItem.Status status(String raw) {
        if (raw == null) return AuctionItem.Status.ACTIVE;
        try {
            return AuctionItem.Status.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return AuctionItem.Status.ACTIVE;
        }
    }
}
