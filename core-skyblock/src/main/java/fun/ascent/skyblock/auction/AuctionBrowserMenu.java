package fun.ascent.skyblock.auction;

import fun.ascent.skyblock.auction.vars.AuctionCategory;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.menus.gui.banker.BankSignGUI;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.MinecraftServer;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static fun.ascent.common.StringUtility.text;

/** Hypixel-style Auctions Browser: categories, pagination, search, sorting, rarity & BIN filters. */
final class AuctionBrowserMenu {

    private static final AuctionCategory[] CATEGORIES = AuctionCategory.values();
    private static final int[] CATEGORY_SLOTS = {0, 1, 2, 3, 4, 5};
    private static final int[] RESULT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };
    private static final int PER_PAGE = RESULT_SLOTS.length;
    private static final String[] SORT_NAMES = {
            "Highest Price", "Lowest Price", "Ending Soon", "Most Bids", "Recently Listed"
    };
    private static final Rarity[] TIER_CYCLE = {
            null, Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC, Rarity.LEGENDARY,
            Rarity.MYTHIC, Rarity.DIVINE, Rarity.SPECIAL, Rarity.VERY_SPECIAL
    };

    private static final Map<UUID, BrowserState> STATES = new ConcurrentHashMap<>();

    private static final class BrowserState {
        AuctionCategory category = AuctionCategory.WEAPONS;
        int page = 0;
        String search = "";
        int sort = 0;
        Rarity tier = null;
        int binFilter = 0; // 0 = all, 1 = BIN only, 2 = auctions only
    }

    private AuctionBrowserMenu() {
    }

    static void clearState(UUID uuid) {
        if (uuid != null) STATES.remove(uuid);
    }

    private static BrowserState state(UUID uuid) {
        return STATES.computeIfAbsent(uuid, k -> new BrowserState());
    }

    static void open(SkyblockPlayer player) {
        open(player, state(player.getUuid()));
    }

    private static void open(SkyblockPlayer player, BrowserState state) {
        List<AuctionItem> results = filterAndSort(state);
        int maxPage = maxPage(results.size());
        if (state.page > maxPage) state.page = maxPage;
        if (state.page < 0) state.page = 0;
        int page = state.page;

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, text("Auctions Browser"));
        ItemStack filler = AuctionUi.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) inv.setItemStack(i, filler);

        // Category tabs
        for (int i = 0; i < CATEGORIES.length && i < CATEGORY_SLOTS.length; i++) {
            AuctionCategory cat = CATEGORIES[i];
            boolean selected = cat == state.category;
            Material mat = Material.fromKey(cat.materialName.toLowerCase(Locale.ROOT));
            if (mat == null) mat = Material.STONE;
            ItemStack tab = AuctionUi.icon(mat, cat.displayName, List.of(
                    selected ? "<green>Currently viewing!" : "<gray>Click to view!",
                    "",
                    "<dark_gray>" + cat.displayName.replace('<', ' ').replace('>', ' ').trim() + " auctions"
            ));
            if (selected) tab = AuctionUi.glowing(tab);
            inv.setItemStack(CATEGORY_SLOTS[i], tab);
        }

        // Results
        Map<Integer, String> slotToListing = new HashMap<>();
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE; i++) {
            int index = start + i;
            if (index >= results.size()) break;
            AuctionItem listing = results.get(index);
            int slot = RESULT_SLOTS[i];
            inv.setItemStack(slot, AuctionUi.browseDisplay(listing));
            slotToListing.put(slot, listing.id);
        }

        // Bottom controls
        inv.setItemStack(45, AuctionUi.icon(Material.OAK_SIGN, "<green>Search", List.of(
                "<gray>Find items by name!",
                "",
                "<gray>Query: <green>" + (state.search.isBlank() ? "<gray>None" : AuctionRegistry.escape(state.search)),
                "",
                "<gray>Right-click to clear search.",
                "<yellow>Click to search!"
        )));

        inv.setItemStack(46, AuctionUi.icon(Material.ARROW, "<green>Previous Page", List.of(
                "<gray>Page <white>" + (page + 1) + "<gray>/<white>" + (maxPage + 1),
                page > 0 ? "<yellow>Click to go back a page!" : "<red>You are on the first page!"
        )));

        List<String> sortLore = new ArrayList<>();
        sortLore.add("<gray>Sort auctions by:");
        for (int i = 0; i < SORT_NAMES.length; i++) {
            sortLore.add((i == state.sort ? "<green>▶ " : "<gray>  ") + SORT_NAMES[i]);
        }
        sortLore.add("");
        sortLore.add("<yellow>Click to change sort!");
        inv.setItemStack(47, AuctionUi.icon(Material.HOPPER, "<gold>Sort: <yellow>" + SORT_NAMES[state.sort], sortLore));

        String tierName = state.tier == null ? "<green>All Tiers"
                : state.tier.getRarityColor() + state.tier.name();
        inv.setItemStack(48, AuctionUi.icon(Material.ENDER_EYE, "<gold>Item Tier: <yellow>" + tierName, List.of(
                "<gray>Filter auctions by rarity.",
                "",
                "<gray>Current: " + tierName,
                "",
                "<yellow>Click to cycle tiers!"
        )));

        inv.setItemStack(49, AuctionUi.icon(Material.ARROW, "<green>Go Back", List.of(
                "<gray>To Auction House"
        )));

        Material binMat;
        String binName;
        if (state.binFilter == 1) {
            binMat = Material.GOLD_INGOT;
            binName = "<gold>BIN Filter: <yellow>BIN Only";
        } else if (state.binFilter == 2) {
            binMat = Material.GOLD_BLOCK;
            binName = "<gold>BIN Filter: <yellow>Auctions Only";
        } else {
            binMat = Material.POWERED_RAIL;
            binName = "<gold>BIN Filter: <yellow>Show All";
        }
        inv.setItemStack(50, AuctionUi.icon(binMat, binName, List.of(
                "<gray>Show all listings, only BINs,",
                "<gray>or only timed auctions.",
                "",
                "<yellow>Click to switch filter!"
        )));

        inv.setItemStack(51, AuctionUi.icon(Material.COMPARATOR, "<red>Reset Settings", List.of(
                "<gray>Reset all filters, search and sorting.",
                "",
                "<yellow>Click to reset!"
        )));

        inv.setItemStack(52, AuctionUi.icon(Material.ARROW, "<green>Next Page", List.of(
                "<gray>Page <white>" + (page + 1) + "<gray>/<white>" + (maxPage + 1),
                page < maxPage ? "<yellow>Click to go to the next page!" : "<red>You are on the last page!"
        )));

        int shown = Math.max(0, Math.min(PER_PAGE, results.size() - start));
        inv.setItemStack(53, AuctionUi.icon(Material.PAPER, "<gold>Page " + (page + 1) + "/" + (maxPage + 1), List.of(
                "<gray>Showing <yellow>" + shown + "<gray> of <yellow>" + results.size() + "<gray> auctions.",
                "",
                "<gray>Category: " + state.category.displayName,
                "<gray>Search: <white>" + (state.search.isBlank() ? "None" : AuctionRegistry.escape(state.search))
        )));

        final int finalMaxPage = maxPage;
        AuctionUi.bind(player, inv, (p, inventory, slot, click, top) -> {
            if (!top) return;
            for (int i = 0; i < CATEGORY_SLOTS.length && i < CATEGORIES.length; i++) {
                if (slot == CATEGORY_SLOTS[i]) {
                    state.category = CATEGORIES[i];
                    state.page = 0;
                    AuctionUi.clickSound(p);
                    open(p, state);
                    return;
                }
            }
            String listingId = slotToListing.get(slot);
            if (listingId != null) {
                AuctionUi.clickSound(p);
                AuctionViewMenu.open(p, listingId, AuctionUi.BackTarget.BROWSE);
                return;
            }
            switch (slot) {
                case 45 -> {
                    if (click instanceof Click.Right) {
                        state.search = "";
                        state.page = 0;
                        AuctionUi.clickSound(p);
                        open(p, state);
                    } else {
                        openSearchSign(p, state);
                    }
                }
                case 46 -> {
                    if (state.page > 0) {
                        state.page--;
                        AuctionUi.clickSound(p);
                        open(p, state);
                    } else {
                        AuctionUi.errorSound(p);
                    }
                }
                case 47 -> {
                    state.sort = (state.sort + 1) % SORT_NAMES.length;
                    state.page = 0;
                    AuctionUi.clickSound(p);
                    open(p, state);
                }
                case 48 -> {
                    int current = 0;
                    for (int i = 0; i < TIER_CYCLE.length; i++) {
                        if (TIER_CYCLE[i] == state.tier) {
                            current = i;
                            break;
                        }
                    }
                    state.tier = TIER_CYCLE[(current + 1) % TIER_CYCLE.length];
                    state.page = 0;
                    AuctionUi.clickSound(p);
                    open(p, state);
                }
                case 49 -> {
                    AuctionUi.clickSound(p);
                    AuctionMainMenu.open(p);
                }
                case 50 -> {
                    state.binFilter = (state.binFilter + 1) % 3;
                    state.page = 0;
                    AuctionUi.clickSound(p);
                    open(p, state);
                }
                case 51 -> {
                    state.category = AuctionCategory.WEAPONS;
                    state.page = 0;
                    state.search = "";
                    state.sort = 0;
                    state.tier = null;
                    state.binFilter = 0;
                    AuctionUi.clickSound(p);
                    open(p, state);
                }
                case 52 -> {
                    if (state.page < finalMaxPage) {
                        state.page++;
                        AuctionUi.clickSound(p);
                        open(p, state);
                    } else {
                        AuctionUi.errorSound(p);
                    }
                }
                default -> {
                }
            }
        }, () -> {
        });
    }

    private static void openSearchSign(SkyblockPlayer player, BrowserState state) {
        AuctionUi.closeForSign(player);
        BankSignGUI.open(player, new String[]{"Enter search", "query below:"}).thenAccept(raw ->
                MinecraftServer.getSchedulerManager().scheduleNextTick(() -> {
                    if (!player.isOnline()) return;
                    String query = raw == null ? "" : raw.trim();
                    if (query.length() > 32) query = query.substring(0, 32);
                    state.search = query;
                    state.page = 0;
                    open(player, state);
                }));
    }

    private static int maxPage(int total) {
        return total <= 0 ? 0 : (total - 1) / PER_PAGE;
    }

    private static List<AuctionItem> filterAndSort(BrowserState state) {
        List<AuctionItem> all = AuctionRegistry.getActiveAuctions();
        String query = state.search == null ? "" : state.search.trim().toLowerCase(Locale.ROOT);
        List<AuctionItem> out = new ArrayList<>();
        for (AuctionItem a : all) {
            if (state.category != null && a.category != state.category) continue;
            if (state.tier != null && !state.tier.name().equals(a.rarity)) continue;
            if (state.binFilter == 1 && !a.bin) continue;
            if (state.binFilter == 2 && a.bin) continue;
            if (!query.isEmpty()) {
                String hay = a.searchName != null ? a.searchName
                        : ((a.itemName != null ? a.itemName : "") + " " + (a.itemId != null ? a.itemId : ""))
                        .toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }
            out.add(a);
        }
        out.sort((x, y) -> switch (state.sort) {
            case 1 -> {
                int c = Double.compare(x.currentPrice(), y.currentPrice());
                yield c != 0 ? c : Long.compare(y.createdAt, x.createdAt);
            }
            case 2 -> {
                int c = Long.compare(x.endTime, y.endTime);
                yield c != 0 ? c : Double.compare(y.currentPrice(), x.currentPrice());
            }
            case 3 -> {
                int c = Integer.compare(y.bids.size(), x.bids.size());
                yield c != 0 ? c : Double.compare(y.currentPrice(), x.currentPrice());
            }
            case 4 -> Long.compare(y.createdAt, x.createdAt);
            default -> {
                int c = Double.compare(y.currentPrice(), x.currentPrice());
                yield c != 0 ? c : Long.compare(y.createdAt, x.createdAt);
            }
        });
        return out;
    }
}
