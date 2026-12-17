package fun.ascent.skyblock.auction;

import fun.ascent.common.StringUtility;
import fun.ascent.database.PlayerRepository;
import fun.ascent.skyblock.auction.vars.AuctionCategory;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryCloseEvent;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.timer.TaskSchedule;
import org.bson.Document;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Core Hypixel-style Auction House logic: listings, bids, BIN, fees/taxes,
 * expiry, claims, refunds, persistence and concurrency protection.
 *
 * All mutating operations and balance changes are serialized on this class's
 * monitor. Item claims and coin payouts are guarded by persisted idempotency
 * flags so duplicate clicks / double claims cannot duplicate items or coins.
 */
public class AuctionRegistry {

    private static final UUID STORAGE_UUID = UUID.fromString("00000000-0000-0000-0000-00000000a0c7");
    private static final String STORAGE_SECTION = "auction_house";

    public static final long HOUR_MS = TimeUnit.HOURS.toMillis(1);
    public static final long[] DURATIONS = {HOUR_MS, HOUR_MS * 6, HOUR_MS * 12, HOUR_MS * 24, HOUR_MS * 48};
    public static final long MIN_DURATION_MS = HOUR_MS;
    public static final long MAX_DURATION_MS = HOUR_MS * 48;
    public static final long EXTEND_WINDOW_MS = TimeUnit.MINUTES.toMillis(2);
    public static final int MAX_ACTIVE_LISTINGS = 14;
    public static final double MAX_PRICE = 1_000_000_000_000.0;
    public static final double SALE_TAX_THRESHOLD = 1_000_000.0;
    public static final double SALE_TAX_RATE = 0.01;
    public static final double MIN_BID_INCREMENT = 0.025;
    private static final int MAX_BID_HISTORY = 20;

    /** Snapshot-friendly backing list; mutate only while holding the registry lock. */
    public static final List<AuctionItem> allAuctions = new ArrayList<>();
    private static final Map<UUID, Double> pendingRefunds = new ConcurrentHashMap<>();

    private static boolean initialised;
    private static boolean loaded;

    private AuctionRegistry() {
    }

    // ------------------------------------------------------------------
    // Lifecycle / persistence
    // ------------------------------------------------------------------

    public static synchronized void initialise() {
        if (initialised) return;
        initialised = true;
        loadLocked();
        var handler = MinecraftServer.getGlobalEventHandler();
        handler.addListener(InventoryPreClickEvent.class, AuctionUi::handlePreClick);
        handler.addListener(InventoryCloseEvent.class, AuctionUi::handleClose);
        handler.addListener(PlayerSpawnEvent.class, event -> {
            if (event.getPlayer() instanceof SkyblockPlayer sp) {
                claimPendingRefunds(sp);
            }
        });
        handler.addListener(PlayerDisconnectEvent.class, event -> AuctionUi.clearPlayer(event.getPlayer().getUuid()));
        MinecraftServer.getSchedulerManager().buildTask(AuctionRegistry::tick)
                .delay(TaskSchedule.seconds(1))
                .repeat(TaskSchedule.seconds(1))
                .schedule();
    }

    private static void ensureLoaded() {
        if (!loaded) {
            if (!initialised) {
                initialise();
            } else {
                loadLocked();
            }
        }
    }

    private static synchronized void loadLocked() {
        if (loaded) return;
        loaded = true;
        allAuctions.clear();
        pendingRefunds.clear();
        try {
            Document section = PlayerRepository.getSection(STORAGE_UUID, STORAGE_SECTION);
            if (section != null) {
                Object rawAuctions = section.get("auctions");
                if (rawAuctions instanceof List<?> list) {
                    for (Object o : list) {
                        if (o instanceof Document doc) {
                            AuctionItem a = AuctionSerializer.fromDocument(doc);
                            if (a != null) allAuctions.add(a);
                        }
                    }
                }
                Object rawRefunds = section.get("refunds");
                if (rawRefunds instanceof List<?> list) {
                    for (Object o : list) {
                        if (o instanceof Document doc) {
                            Object id = doc.get("uuid");
                            Object amount = doc.get("amount");
                            if (id instanceof String s && amount instanceof Number n) {
                                try {
                                    double value = n.doubleValue();
                                    if (Double.isFinite(value) && value > 0) {
                                        pendingRefunds.merge(UUID.fromString(s), value, Double::sum);
                                    }
                                } catch (IllegalArgumentException ignored) {
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[AuctionHouse] Could not load persisted auctions (continuing in memory): " + e.getMessage());
        }
        System.out.println("[AuctionHouse] Loaded " + allAuctions.size() + " auctions, "
                + pendingRefunds.size() + " pending refunds.");
    }

    /** Must hold the registry monitor. */
    private static void saveLocked() {
        try {
            Document section = new Document();
            List<Document> auctionDocs = new ArrayList<>(allAuctions.size());
            for (AuctionItem a : allAuctions) {
                auctionDocs.add(AuctionSerializer.toDocument(a));
            }
            section.put("auctions", auctionDocs);
            List<Document> refunds = new ArrayList<>();
            pendingRefunds.forEach((uuid, amount) -> {
                Document d = new Document();
                d.put("uuid", uuid.toString());
                d.put("amount", amount);
                refunds.add(d);
            });
            section.put("refunds", refunds);
            PlayerRepository.setSection(STORAGE_UUID, STORAGE_SECTION, section);
        } catch (Exception e) {
            System.err.println("[AuctionHouse] Failed to save auctions: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Fees / taxes
    // ------------------------------------------------------------------

    /** Listing fee: auction = 5% of start price, BIN = 1%/2%/2.5% tiered, plus a small duration fee. */
    public static double calculateListingFee(double price, boolean bin, long durationMs) {
        if (!Double.isFinite(price) || price <= 0) return 0;
        price = Math.floor(Math.min(price, MAX_PRICE));
        double baseRate;
        if (bin) {
            if (price > 100_000_000.0) baseRate = 0.025;
            else if (price >= 10_000_000.0) baseRate = 0.02;
            else baseRate = 0.01;
        } else {
            baseRate = 0.05;
        }
        long duration = Math.max(MIN_DURATION_MS, Math.min(durationMs, MAX_DURATION_MS));
        double days = duration / (double) TimeUnit.DAYS.toMillis(1);
        double durationRate = 0.01 * days;
        return Math.max(1.0, Math.ceil(price * baseRate + price * durationRate));
    }

    /**
     * Hypixel-style collection tax: listings above 1,000,000 coins pay 1%,
     * capped so the seller always receives at least 1,000,000 coins.
     */
    public static double calculateSaleTax(double soldPrice) {
        if (!Double.isFinite(soldPrice) || soldPrice <= SALE_TAX_THRESHOLD) return 0;
        double rawTax = soldPrice * SALE_TAX_RATE;
        return Math.max(0, Math.min(rawTax, soldPrice - SALE_TAX_THRESHOLD));
    }

    public static double netProceeds(double soldPrice) {
        if (!Double.isFinite(soldPrice) || soldPrice <= 0) return 0;
        return Math.floor(soldPrice - calculateSaleTax(soldPrice));
    }

    public static double minimumNextBid(AuctionItem listing) {
        if (listing == null) return 0;
        if (listing.highestBidder == null) return listing.price;
        return Math.max(listing.highestBid + 1.0, Math.ceil(listing.highestBid * (1.0 + MIN_BID_INCREMENT)));
    }

    // ------------------------------------------------------------------
    // Coin helpers (never allow negative / NaN balances)
    // ------------------------------------------------------------------

    private static boolean canAfford(SkyblockPlayer player, double amount) {
        if (!Double.isFinite(amount) || amount < 0) return false;
        double bal = player.getCoins();
        return Double.isFinite(bal) && bal + 1e-6 >= amount;
    }

    private static boolean takeCoins(SkyblockPlayer player, double amount) {
        if (!Double.isFinite(amount) || amount < 0) return false;
        double bal = player.getCoins();
        if (!Double.isFinite(bal) || bal + 1e-6 < amount) return false;
        double next = bal - amount;
        player.setCoins(next < 0 ? 0 : next);
        return true;
    }

    private static void grantCoins(SkyblockPlayer player, double amount) {
        if (!Double.isFinite(amount) || amount <= 0) return;
        double bal = player.getCoins();
        if (!Double.isFinite(bal) || bal < 0) bal = 0;
        player.setCoins(bal + amount);
    }

    private static void giveCoinsOrQueueRefund(UUID uuid, double amount) {
        if (uuid == null || !Double.isFinite(amount) || amount <= 0) return;
        SkyblockPlayer online = findOnline(uuid);
        if (online != null && online.getActiveProfileData() != null) {
            grantCoins(online, amount);
            online.sendMessage(StringUtility.text("<red>You have been outbid! <gray>Your bid of <gold>"
                    + coins(amount) + " coins <gray>was refunded."));
        } else {
            pendingRefunds.merge(uuid, amount, Double::sum);
        }
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    private static void processExpiredLocked(long now) {
        boolean changed = false;
        for (AuctionItem a : new ArrayList<>(allAuctions)) {
            if (a.status != AuctionItem.Status.ACTIVE || now < a.endTime) continue;
            changed = true;
            if (a.bin) {
                a.status = AuctionItem.Status.EXPIRED;
                a.itemClaimed = false;
                SkyblockPlayer seller = findOnline(a.sellerUUID);
                if (seller != null) {
                    seller.sendMessage(StringUtility.text("<red>Your auction for <yellow>" + itemLabel(a)
                            + " <red>has expired! <gray>Reclaim it in My Auctions."));
                }
            } else if (a.highestBidder != null) {
                a.status = AuctionItem.Status.SOLD;
                a.buyerUUID = a.highestBidder;
                a.buyerName = a.highestBidderName;
                a.soldPrice = a.highestBid;
                a.soldAt = now;
                a.sellerClaimed = false;
                a.buyerClaimed = false;
                SkyblockPlayer buyer = findOnline(a.buyerUUID);
                if (buyer != null) {
                    buyer.sendMessage(StringUtility.text("<green>Auction ended! <gray>You won <yellow>" + itemLabel(a)
                            + "<gray> for <gold>" + coins(a.soldPrice) + " coins<gray>! <yellow>Collect it in Your Bids."));
                }
                SkyblockPlayer seller = findOnline(a.sellerUUID);
                if (seller != null) {
                    seller.sendMessage(StringUtility.text("<green>Auction sold! <gray>Your <yellow>" + itemLabel(a)
                            + "<gray> sold to <yellow>" + escape(a.buyerName) + "<gray> for <gold>"
                            + coins(a.soldPrice) + " coins<gray>! <yellow>Collect coins in My Auctions."));
                }
            } else {
                a.status = AuctionItem.Status.EXPIRED;
                a.itemClaimed = false;
                SkyblockPlayer seller = findOnline(a.sellerUUID);
                if (seller != null) {
                    seller.sendMessage(StringUtility.text("<red>Your auction for <yellow>" + itemLabel(a)
                            + " <red>has expired! <gray>Reclaim it in My Auctions."));
                }
            }
        }
        if (changed) saveLocked();
    }

    public static synchronized void tick() {
        ensureLoaded();
        processExpiredLocked(System.currentTimeMillis());
    }

    public static synchronized List<AuctionItem> getActiveAuctions() {
        ensureLoaded();
        processExpiredLocked(System.currentTimeMillis());
        List<AuctionItem> out = new ArrayList<>();
        for (AuctionItem a : allAuctions) {
            if (a.status == AuctionItem.Status.ACTIVE) out.add(a);
        }
        return out;
    }

    public static synchronized AuctionItem getAuction(String id) {
        ensureLoaded();
        processExpiredLocked(System.currentTimeMillis());
        if (id == null) return null;
        for (AuctionItem a : allAuctions) {
            if (id.equals(a.id)) return a;
        }
        return null;
    }

    /** Seller listings that still need attention or are active. */
    public static synchronized List<AuctionItem> getMyListings(UUID playerUuid) {
        ensureLoaded();
        processExpiredLocked(System.currentTimeMillis());
        List<AuctionItem> out = new ArrayList<>();
        if (playerUuid == null) return out;
        for (AuctionItem a : new ArrayList<>(allAuctions)) {
            if (!playerUuid.equals(a.sellerUUID)) continue;
            boolean show;
            if (a.status == AuctionItem.Status.ACTIVE) show = true;
            else if (a.status == AuctionItem.Status.SOLD) show = !a.sellerClaimed;
            else show = !a.itemClaimed;
            if (show) out.add(a);
        }
        out.sort((x, y) -> Long.compare(y.createdAt, x.createdAt));
        return out;
    }

    /** Active bids placed by the player plus won items still waiting to be collected. */
    public static synchronized List<AuctionItem> getPlayerBids(UUID playerUuid) {
        ensureLoaded();
        processExpiredLocked(System.currentTimeMillis());
        List<AuctionItem> out = new ArrayList<>();
        if (playerUuid == null) return out;
        for (AuctionItem a : new ArrayList<>(allAuctions)) {
            boolean activeBid = a.status == AuctionItem.Status.ACTIVE && playerUuid.equals(a.highestBidder);
            boolean wonUnclaimed = a.status == AuctionItem.Status.SOLD && playerUuid.equals(a.buyerUUID) && !a.buyerClaimed;
            if (activeBid || wonUnclaimed) out.add(a);
        }
        out.sort((x, y) -> {
            boolean xWon = x.status == AuctionItem.Status.SOLD;
            boolean yWon = y.status == AuctionItem.Status.SOLD;
            if (xWon != yWon) return xWon ? -1 : 1;
            return Long.compare(x.endTime, y.endTime);
        });
        return out;
    }

    public static synchronized double getPendingRefund(UUID playerUuid) {
        if (playerUuid == null) return 0;
        return pendingRefunds.getOrDefault(playerUuid, 0.0);
    }

    public static synchronized List<AuctionItem> getAuctionsByCategory(AuctionCategory category) {
        List<AuctionItem> out = new ArrayList<>();
        for (AuctionItem a : getActiveAuctions()) {
            if (category == null || a.category == category) out.add(a);
        }
        return out;
    }

    public static synchronized List<AuctionItem> getAuctionsByPlayer(UUID playerUUID) {
        List<AuctionItem> result = new ArrayList<>();
        for (AuctionItem a : new ArrayList<>(allAuctions)) {
            if (playerUUID != null && playerUUID.equals(a.sellerUUID)) result.add(a);
        }
        return result;
    }

    // ------------------------------------------------------------------
    // Create
    // ------------------------------------------------------------------

    public static synchronized boolean createAuction(SkyblockPlayer player, int inventorySlot, ItemStack expectedItem,
                                                      double price, long durationMs, boolean bin) {
        ensureLoaded();
        if (player == null) return false;
        long now = System.currentTimeMillis();

        if (inventorySlot < 0 || inventorySlot >= 36) {
            player.sendMessage(StringUtility.text("<red>Select an item in your inventory first!"));
            return false;
        }
        ItemStack current = player.getInventory().getItemStack(inventorySlot);
        if (!sameStack(current, expectedItem)) {
            player.sendMessage(StringUtility.text("<red>That item changed! Click it in your inventory to select it again."));
            return false;
        }
        SkyblockItem sbItem = SkyblockItem.fromStack(current);
        if (sbItem == null) {
            player.sendMessage(StringUtility.text("<red>You can only auction Skyblock items!"));
            return false;
        }
        if (!Double.isFinite(price) || price < 1) {
            player.sendMessage(StringUtility.text("<red>You must set a valid price of at least 1 coin!"));
            return false;
        }
        double cleanPrice = Math.floor(price);
        if (cleanPrice > MAX_PRICE) {
            player.sendMessage(StringUtility.text("<red>That price is too high!"));
            return false;
        }
        if (durationMs < MIN_DURATION_MS || durationMs > MAX_DURATION_MS) {
            player.sendMessage(StringUtility.text("<red>Invalid auction duration!"));
            return false;
        }

        int active = countSellerListings(player.getUuid());
        if (active >= MAX_ACTIVE_LISTINGS) {
            player.sendMessage(StringUtility.text("<red>Reached the active auctions limit! <gray>(" + MAX_ACTIVE_LISTINGS + ")"));
            return false;
        }

        double fee = calculateListingFee(cleanPrice, bin, durationMs);
        if (!canAfford(player, fee)) {
            player.sendMessage(StringUtility.text("<red>You don't have enough coins to pay the listing fee of <gold>"
                    + coins(fee) + " coins<red>!"));
            return false;
        }

        // All validation passed: atomically remove the item and charge the fee.
        player.getInventory().setItemStack(inventorySlot, ItemStack.AIR);
        if (!takeCoins(player, fee)) {
            // Should never happen (checked above), restore item defensively.
            player.getInventory().addItemStack(current);
            player.sendMessage(StringUtility.text("<red>You don't have enough coins to pay the listing fee!"));
            return false;
        }

        AuctionItem a = new AuctionItem();
        a.id = UUID.randomUUID().toString();
        a.itemStack = current;
        a.itemId = sbItem.getItemId();
        a.itemName = plainName(current, sbItem);
        a.rarity = sbItem.getRarity() != null ? sbItem.getRarity().name() : null;
        a.searchName = (a.itemName + " " + a.itemId).toLowerCase(Locale.ROOT);
        a.sellerUUID = player.getUuid();
        a.sellerName = player.getUsername();
        a.category = categorize(sbItem);
        a.bin = bin;
        a.price = cleanPrice;
        a.highestBid = 0;
        a.highestBidder = null;
        a.highestBidderName = null;
        a.createdAt = now;
        a.endTime = now + durationMs;
        a.status = AuctionItem.Status.ACTIVE;
        allAuctions.add(a);
        saveLocked();

        player.sendMessage(StringUtility.text("<green>Success! <gray>Listed <yellow>" + itemLabel(a) + "<gray> for <gold>"
                + coins(cleanPrice) + " coins <gray>(" + (bin ? "BIN" : "Auction") + ", "
                + StringUtility.formatTimeLeft(durationMs) + ")<gray>. <dark_gray>Fee: <gold>" + coins(fee) + " coins"));
        return true;
    }

    private static int countSellerListings(UUID seller) {
        int count = 0;
        for (AuctionItem a : allAuctions) {
            if (!seller.equals(a.sellerUUID)) continue;
            if (a.status == AuctionItem.Status.ACTIVE) count++;
            else if (a.status == AuctionItem.Status.SOLD && !a.sellerClaimed) count++;
            else if ((a.status == AuctionItem.Status.EXPIRED || a.status == AuctionItem.Status.CANCELLED) && !a.itemClaimed) count++;
        }
        return count;
    }

    private static boolean sameStack(ItemStack a, ItemStack b) {
        if (a == null || b == null || a.isAir() || b.isAir()) return false;
        if (a.amount() != b.amount()) return false;
        if (!a.isSimilar(b)) return false;
        return Objects.equals(ItemNBT.getUuid(a), ItemNBT.getUuid(b));
    }

    // ------------------------------------------------------------------
    // Bidding
    // ------------------------------------------------------------------

    public static synchronized boolean placeBid(SkyblockPlayer player, String auctionId, double amount) {
        ensureLoaded();
        if (player == null) return false;
        long now = System.currentTimeMillis();
        processExpiredLocked(now);
        AuctionItem a = findLocked(auctionId);
        if (a == null) {
            player.sendMessage(StringUtility.text("<red>This auction no longer exists!"));
            return false;
        }
        if (a.status != AuctionItem.Status.ACTIVE || now >= a.endTime) {
            player.sendMessage(StringUtility.text("<red>This auction has already ended!"));
            return false;
        }
        if (a.bin) {
            player.sendMessage(StringUtility.text("<red>This is a BIN auction. Buy it instead of bidding!"));
            return false;
        }
        if (player.getUuid().equals(a.sellerUUID)) {
            player.sendMessage(StringUtility.text("<red>You cannot bid on your own auction!"));
            return false;
        }
        if (!Double.isFinite(amount)) {
            player.sendMessage(StringUtility.text("<red>Invalid bid amount!"));
            return false;
        }
        double bid = Math.floor(amount);
        double minBid = minimumNextBid(a);
        if (bid < minBid) {
            player.sendMessage(StringUtility.text("<red>Your bid is too low! <gray>Minimum bid: <gold>"
                    + coins(minBid) + " coins"));
            return false;
        }
        if (bid > MAX_PRICE) {
            player.sendMessage(StringUtility.text("<red>That bid is too high!"));
            return false;
        }

        boolean sameBidder = player.getUuid().equals(a.highestBidder);
        double required = sameBidder ? bid - a.highestBid : bid;
        if (!canAfford(player, required)) {
            player.sendMessage(StringUtility.text("<red>You don't have enough coins! <gray>Required: <gold>"
                    + coins(required) + " coins"));
            return false;
        }
        if (!takeCoins(player, required)) {
            player.sendMessage(StringUtility.text("<red>You don't have enough coins!"));
            return false;
        }

        UUID previousBidder = a.highestBidder;
        double previousBid = a.highestBid;
        String previousBidderName = a.highestBidderName;

        if (previousBidder != null && !previousBidder.equals(player.getUuid())) {
            giveCoinsOrQueueRefund(previousBidder, previousBid);
            SkyblockPlayer seller = findOnline(a.sellerUUID);
            if (seller != null && !seller.getUuid().equals(previousBidder)) {
                // Seller notification is optional; keep chat quiet like Hypixel.
            }
        }

        a.highestBid = bid;
        a.highestBidder = player.getUuid();
        a.highestBidderName = player.getUsername();
        a.bids.add(new AuctionItem.BidRecord(player.getUsername(), bid, now));
        while (a.bids.size() > MAX_BID_HISTORY) a.bids.remove(0);
        boolean extended = false;
        if (a.endTime - now < EXTEND_WINDOW_MS) {
            a.endTime = now + EXTEND_WINDOW_MS;
            extended = true;
        }
        saveLocked();

        player.sendMessage(StringUtility.text("<green>Bid placed! <gray>You are now the highest bidder for <yellow>"
                + itemLabel(a) + "<gray> at <gold>" + coins(bid) + " coins<gray>."
                + (extended ? " <yellow>Time extended to 2 minutes!" : "")));
        if (previousBidder != null && !previousBidder.equals(player.getUuid()) && previousBidderName != null) {
            // Outbid message was sent directly to the previous bidder in giveCoinsOrQueueRefund.
        }
        return true;
    }

    // ------------------------------------------------------------------
    // BIN
    // ------------------------------------------------------------------

    public static synchronized boolean buyBin(SkyblockPlayer player, String auctionId) {
        ensureLoaded();
        if (player == null) return false;
        long now = System.currentTimeMillis();
        processExpiredLocked(now);
        AuctionItem a = findLocked(auctionId);
        if (a == null) {
            player.sendMessage(StringUtility.text("<red>This auction no longer exists!"));
            return false;
        }
        if (a.status != AuctionItem.Status.ACTIVE || now >= a.endTime) {
            player.sendMessage(StringUtility.text("<red>This auction has already ended!"));
            return false;
        }
        if (!a.bin) {
            player.sendMessage(StringUtility.text("<red>This is not a BIN auction!"));
            return false;
        }
        if (player.getUuid().equals(a.sellerUUID)) {
            player.sendMessage(StringUtility.text("<red>You cannot buy your own auction!"));
            return false;
        }
        double price = a.price;
        if (!Double.isFinite(price) || price < 1 || price > MAX_PRICE) {
            player.sendMessage(StringUtility.text("<red>Invalid auction price!"));
            return false;
        }
        if (!canAfford(player, price) || !takeCoins(player, price)) {
            player.sendMessage(StringUtility.text("<red>You don't have enough coins! <gray>Price: <gold>"
                    + coins(price) + " coins"));
            return false;
        }

        a.status = AuctionItem.Status.SOLD;
        a.buyerUUID = player.getUuid();
        a.buyerName = player.getUsername();
        a.soldPrice = price;
        a.soldAt = now;
        a.sellerClaimed = false;
        a.buyerClaimed = false;
        a.bids.add(new AuctionItem.BidRecord(player.getUsername(), price, now));
        while (a.bids.size() > MAX_BID_HISTORY) a.bids.remove(0);
        saveLocked();

        player.sendMessage(StringUtility.text("<green>Purchase successful! <gray>You bought <yellow>" + itemLabel(a)
                + "<gray> for <gold>" + coins(price) + " coins<gray>! <yellow>Collect it in Your Bids."));
        SkyblockPlayer seller = findOnline(a.sellerUUID);
        if (seller != null) {
            seller.sendMessage(StringUtility.text("<green>Auction sold! <gray>Your <yellow>" + itemLabel(a)
                    + "<gray> sold to <yellow>" + escape(player.getUsername()) + "<gray> for <gold>"
                    + coins(price) + " coins<gray>! <yellow>Collect coins in My Auctions."));
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Cancel / claims
    // ------------------------------------------------------------------

    /** Cancel an own listing with no bids; returns the item immediately when possible. */
    public static synchronized boolean cancelAuction(SkyblockPlayer player, String auctionId) {
        ensureLoaded();
        if (player == null) return false;
        long now = System.currentTimeMillis();
        processExpiredLocked(now);
        AuctionItem a = findLocked(auctionId);
        if (a == null) {
            player.sendMessage(StringUtility.text("<red>This auction no longer exists!"));
            return false;
        }
        if (!player.getUuid().equals(a.sellerUUID)) {
            player.sendMessage(StringUtility.text("<red>You can only cancel your own auction!"));
            return false;
        }
        if (a.status != AuctionItem.Status.ACTIVE || now >= a.endTime) {
            player.sendMessage(StringUtility.text("<red>This auction has already ended!"));
            return false;
        }
        if (a.highestBidder != null) {
            player.sendMessage(StringUtility.text("<red>You cannot cancel an auction that already has bids!"));
            return false;
        }
        if (a.bin) {
            // No buyer yet; allowed to cancel like an unbid auction.
        }
        a.status = AuctionItem.Status.CANCELLED;
        a.endTime = now;
        if (reclaimSellerItem(player, a)) {
            saveLocked();
            player.sendMessage(StringUtility.text("<green>Auction cancelled! <gray>Your <yellow>" + itemLabel(a)
                    + "<gray> has been returned."));
            return true;
        }
        saveLocked();
        player.sendMessage(StringUtility.text("<green>Auction cancelled! <gray>Your inventory is full; reclaim your item in My Auctions."));
        return true;
    }

    public static synchronized boolean claimSoldItem(SkyblockPlayer player, String auctionId) {
        ensureLoaded();
        if (player == null) return false;
        AuctionItem a = findLocked(auctionId);
        if (a == null) {
            player.sendMessage(StringUtility.text("<red>This auction no longer exists!"));
            return false;
        }
        if (a.status != AuctionItem.Status.SOLD || !player.getUuid().equals(a.buyerUUID)) {
            player.sendMessage(StringUtility.text("<red>You did not win this auction!"));
            return false;
        }
        if (a.buyerClaimed) {
            player.sendMessage(StringUtility.text("<red>You already collected this item!"));
            return false;
        }
        if (!deliverBuyerItem(player, a)) {
            player.sendMessage(StringUtility.text("<red>Your inventory is full!"));
            return false;
        }
        saveLocked();
        player.sendMessage(StringUtility.text("<green>You collected <yellow>" + itemLabel(a) + "<green>!"));
        return true;
    }

    public static synchronized boolean claimSaleProceeds(SkyblockPlayer player, String auctionId) {
        ensureLoaded();
        if (player == null) return false;
        AuctionItem a = findLocked(auctionId);
        if (a == null) {
            player.sendMessage(StringUtility.text("<red>This auction no longer exists!"));
            return false;
        }
        if (a.status != AuctionItem.Status.SOLD || !player.getUuid().equals(a.sellerUUID)) {
            player.sendMessage(StringUtility.text("<red>This auction has not sold!"));
            return false;
        }
        if (a.sellerClaimed) {
            player.sendMessage(StringUtility.text("<red>You already collected the coins from this auction!"));
            return false;
        }
        double net = paySeller(player, a);
        saveLocked();
        double tax = calculateSaleTax(a.soldPrice);
        player.sendMessage(StringUtility.text("<green>You collected <gold>" + coins(net) + " coins<green> from selling <yellow>"
                + itemLabel(a) + "<green>!" + (tax > 0 ? " <gray>(Tax: <red>" + coins(tax) + " coins<gray>)" : "")));
        return true;
    }

    public static synchronized boolean claimExpiredItem(SkyblockPlayer player, String auctionId) {
        ensureLoaded();
        if (player == null) return false;
        AuctionItem a = findLocked(auctionId);
        if (a == null) {
            player.sendMessage(StringUtility.text("<red>This auction no longer exists!"));
            return false;
        }
        if (!player.getUuid().equals(a.sellerUUID)) {
            player.sendMessage(StringUtility.text("<red>This is not your auction!"));
            return false;
        }
        if (a.status != AuctionItem.Status.EXPIRED && a.status != AuctionItem.Status.CANCELLED) {
            player.sendMessage(StringUtility.text("<red>There is no item to reclaim from this auction!"));
            return false;
        }
        if (a.itemClaimed) {
            player.sendMessage(StringUtility.text("<red>You already reclaimed this item!"));
            return false;
        }
        if (!reclaimSellerItem(player, a)) {
            player.sendMessage(StringUtility.text("<red>Your inventory is full!"));
            return false;
        }
        saveLocked();
        player.sendMessage(StringUtility.text("<green>You reclaimed <yellow>" + itemLabel(a) + "<green>!"));
        return true;
    }

    /** Deliver all won items to the buyer. Returns number of claims delivered. */
    public static synchronized int claimAllItems(SkyblockPlayer player) {
        ensureLoaded();
        if (player == null) return 0;
        int claimed = 0;
        boolean full = false;
        for (AuctionItem a : new ArrayList<>(allAuctions)) {
            if (a.status != AuctionItem.Status.SOLD || !player.getUuid().equals(a.buyerUUID) || a.buyerClaimed) continue;
            if (deliverBuyerItem(player, a)) claimed++;
            else full = true;
        }
        if (claimed > 0) saveLocked();
        if (claimed == 0) {
            player.sendMessage(StringUtility.text(full ? "<red>Your inventory is full!" : "<red>You have no items to collect!"));
        } else {
            player.sendMessage(StringUtility.text("<green>Collected <yellow>" + claimed + "<green> won auction item"
                    + (claimed == 1 ? "" : "s") + "<green>!" + (full ? " <red>Some items did not fit in your inventory." : "")));
        }
        return claimed;
    }

    /** Claim all seller proceeds and expired/cancelled items. Returns number of claims settled. */
    public static synchronized int claimAllSeller(SkyblockPlayer player) {
        ensureLoaded();
        if (player == null) return 0;
        int claimed = 0;
        double totalCoins = 0;
        boolean full = false;
        for (AuctionItem a : new ArrayList<>(allAuctions)) {
            if (!player.getUuid().equals(a.sellerUUID)) continue;
            if (a.status == AuctionItem.Status.SOLD && !a.sellerClaimed) {
                double net = paySeller(player, a);
                if (net > 0) {
                    totalCoins += net;
                    claimed++;
                }
            } else if ((a.status == AuctionItem.Status.EXPIRED || a.status == AuctionItem.Status.CANCELLED) && !a.itemClaimed) {
                if (reclaimSellerItem(player, a)) claimed++;
                else full = true;
            }
        }
        if (claimed > 0) saveLocked();
        if (claimed == 0) {
            player.sendMessage(StringUtility.text(full ? "<red>Your inventory is full!" : "<red>You have nothing to claim!"));
        } else {
            StringBuilder msg = new StringBuilder("<green>Claimed <yellow>").append(claimed)
                    .append("<green> auction").append(claimed == 1 ? "" : "s");
            if (totalCoins > 0) msg.append(" <green>and collected <gold>").append(coins(totalCoins)).append(" coins");
            msg.append("<green>!");
            if (full) msg.append(" <red>Some items did not fit in your inventory.");
            player.sendMessage(StringUtility.text(msg.toString()));
        }
        return claimed;
    }

    public static synchronized double claimPendingRefunds(SkyblockPlayer player) {
        ensureLoaded();
        if (player == null || player.getActiveProfileData() == null) return 0;
        Double pending = pendingRefunds.remove(player.getUuid());
        if (pending == null || !Double.isFinite(pending) || pending <= 0) return 0;
        grantCoins(player, pending);
        saveLocked();
        player.sendMessage(StringUtility.text("<green>You were refunded <gold>" + coins(pending)
                + " coins<green> from outbid auctions!"));
        return pending;
    }

    // Internal claim helpers; return success.

    private static boolean deliverBuyerItem(SkyblockPlayer player, AuctionItem a) {
        if (a.buyerClaimed) return false;
        if (a.itemStack == null || a.itemStack.isAir()) return false;
        if (!player.getInventory().addItemStack(a.itemStack)) return false;
        // Clear the stored stack and mark claimed in the same locked step.
        a.itemStack = null;
        a.buyerClaimed = true;
        cleanupIfSettled(a);
        return true;
    }

    private static double paySeller(SkyblockPlayer player, AuctionItem a) {
        if (a.sellerClaimed) return 0;
        double net = netProceeds(a.soldPrice);
        if (net <= 0) return 0;
        grantCoins(player, net);
        a.sellerClaimed = true;
        cleanupIfSettled(a);
        return net;
    }

    private static boolean reclaimSellerItem(SkyblockPlayer player, AuctionItem a) {
        if (a.itemClaimed) return false;
        if (a.itemStack == null || a.itemStack.isAir()) return false;
        if (!player.getInventory().addItemStack(a.itemStack)) return false;
        a.itemStack = null;
        a.itemClaimed = true;
        cleanupIfSettled(a);
        return true;
    }

    private static void cleanupIfSettled(AuctionItem a) {
        if (a.status == AuctionItem.Status.SOLD) {
            if (a.sellerClaimed && a.buyerClaimed) allAuctions.remove(a);
        } else if (a.status == AuctionItem.Status.EXPIRED || a.status == AuctionItem.Status.CANCELLED) {
            if (a.itemClaimed) allAuctions.remove(a);
        }
    }

    private static AuctionItem findLocked(String id) {
        if (id == null) return null;
        for (AuctionItem a : allAuctions) {
            if (id.equals(a.id)) return a;
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    public static String coins(double amount) {
        if (!Double.isFinite(amount)) return "0";
        return StringUtility.commaify((long) Math.floor(Math.max(0, amount)));
    }

    public static String escape(String value) {
        return StringUtility.escapeMiniMessage(value == null ? "" : value);
    }

    public static String plainName(ItemStack stack, SkyblockItem fallback) {
        if (stack != null) {
            Component custom = stack.get(net.minestom.server.component.DataComponents.CUSTOM_NAME);
            if (custom != null) {
                String plain = PlainTextComponentSerializer.plainText().serialize(custom);
                if (!plain.isBlank()) return plain;
            }
        }
        if (fallback != null && fallback.getDisplayName() != null) return fallback.getDisplayName();
        return "Unknown Item";
    }

    public static String itemColor(AuctionItem a) {
        if (a == null) return "<white>";
        if (a.rarity != null) {
            try {
                var rarity = fun.ascent.skyblock.item.Rarity.valueOf(a.rarity);
                return rarity.getRarityColor();
            } catch (IllegalArgumentException ignored) {
            }
        }
        return "<white>";
    }

    /** MiniMessage-safe colored item display name (no user input except item name). */
    public static String itemLabel(AuctionItem a) {
        if (a == null) return "<white>Unknown Item";
        String name = a.itemName != null ? a.itemName : "Unknown Item";
        return itemColor(a) + escape(name);
    }

    public static AuctionCategory categorize(SkyblockItem item) {
        if (item == null) return AuctionCategory.TOOLS_MISC;
        var type = item.getItemType();
        if (type != null) {
            if (type.isWeapon()) return AuctionCategory.WEAPONS;
            if (type.isArmor()) return AuctionCategory.ARMOR;
            if (type.isAccessory() || type.isEquipment()) return AuctionCategory.ACCESSORIES;
            if (type.isTool() || type == fun.ascent.skyblock.item.ItemType.REFORGE_STONE) return AuctionCategory.TOOLS_MISC;
        }
        Material material = item.getMaterial();
        if (material != null && material.isBlock()) return AuctionCategory.BLOCKS;
        if (item.getItemId() != null && item.getItemId().contains("POTION")) return AuctionCategory.CONSUMABLES;
        return AuctionCategory.CONSUMABLES;
    }

    public static SkyblockPlayer findOnline(UUID uuid) {
        if (uuid == null) return null;
        for (Player p : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
            if (p instanceof SkyblockPlayer sp && uuid.equals(sp.getUuid())) return sp;
        }
        return null;
    }
}
