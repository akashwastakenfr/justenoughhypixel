package fun.ascent.skyblock.accessories;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.menus.BagsMenu;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static fun.ascent.common.StringUtility.text;

/**
 * Hypixel-style Accessory Bag menu.
 *
 * <p>Top 45 slots (5 rows) are accessory slots; only the slots unlocked by the
 * current bag tier accept accessories. The bottom row holds Go Back, active
 * bonuses, Accessory Power, Close and the bag upgrade button.</p>
 *
 * <p>Clicking an accessory in the player's own inventory while this menu is open
 * stores it in the bag; clicking an accessory in the bag returns it to the
 * inventory. Any bag change persists immediately and recomputes effects.</p>
 */
public class AccessoryBagMenu extends InventoryGUI {

    public static final int ACCESSORY_SLOT_COUNT = 45;
    public static final int BACK_SLOT = 45;
    public static final int BONUSES_SLOT = 47;
    public static final int POWER_SLOT = 48;
    public static final int CLOSE_SLOT = 49;
    public static final int UPGRADE_SLOT = 50;
    public static final int INFO_SLOT = 53;

    private static final AtomicBoolean GLOBAL_LISTENER = new AtomicBoolean(false);

    public AccessoryBagMenu() {
        super("Accessory Bag", InventoryType.CHEST_6_ROW);
    }

    public static void open(SkyblockPlayer player) {
        if (player == null) return;
        ensureGlobalListener();
        new AccessoryBagMenu().open((Player) player);
    }

    /** Maps a 0-based accessory index to its GUI slot (top-left 5x9 grid). */
    public static int slotForIndex(int index) {
        return index >= 0 && index < ACCESSORY_SLOT_COUNT ? index : -1;
    }

    /** Maps a GUI slot to its 0-based accessory index, or -1 if not an accessory slot. */
    public static int indexForSlot(int slot) {
        return slot >= 0 && slot < ACCESSORY_SLOT_COUNT ? slot : -1;
    }

    private static void ensureGlobalListener() {
        if (!GLOBAL_LISTENER.compareAndSet(false, true)) return;
        try {
            MinecraftServer.getGlobalEventHandler().addListener(InventoryPreClickEvent.class, AccessoryBagMenu::onGlobalPreClick);
        } catch (Throwable t) {
            GLOBAL_LISTENER.set(false);
        }
    }

    /**
     * Handles clicks performed in the player's own inventory (the "bottom"
     * inventory) while the Accessory Bag is open. Works whether the server
     * reports the click against the player inventory or the opened window.
     */
    private static void onGlobalPreClick(InventoryPreClickEvent event) {
        Player player = event.getPlayer();
        if (!(player instanceof SkyblockPlayer sp)) return;
        InventoryGUI gui = InventoryGUI.GUI_MAP.get(sp.getUuid());
        if (!(gui instanceof AccessoryBagMenu menu)) return;
        Inventory top = menu.getInventory();
        if (top == null) return;
        int rawSlot;
        if (event.getInventory() == sp.getInventory()) {
            rawSlot = event.getSlot();
        } else if (event.getInventory() == top && event.getSlot() >= top.getSize()) {
            rawSlot = event.getSlot() - top.getSize();
        } else {
            return;
        }
        event.setCancelled(true);
        menu.handleBottomClick(event, sp, rawSlot);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        if (e.player() instanceof SkyblockPlayer sp) {
            rebuild(sp);
        }
    }

    /** Rebuilds every GUI item in place and pushes it to the open inventory. */
    private void rebuild(SkyblockPlayer sp) {
        Player viewer = sp;
        AccessoryBagTier tier = AccessoryManager.getTier(sp);
        int unlocked = tier.slots();
        List<String> ids = AccessoryManager.getBagIds(sp);

        synchronized (items) {
            items.clear();
        }
        fill(FILLER_ITEM);

        for (int i = 0; i < ACCESSORY_SLOT_COUNT; i++) {
            final int index = i;
            if (i >= unlocked) {
                set(new GUIClickableItem(i) {
                    @Override
                    public void run(InventoryPreClickEvent click, Player p) {
                        if (p instanceof SkyblockPlayer sb) clickLockedSlot(sb);
                    }

                    @Override
                    public ItemStack.Builder getItem(Player p) {
                        return lockedSlotItem();
                    }
                });
            } else if (i < ids.size()) {
                set(new GUIClickableItem(i) {
                    @Override
                    public void run(InventoryPreClickEvent click, Player p) {
                        if (p instanceof SkyblockPlayer sb) removeAccessory(sb, index);
                    }

                    @Override
                    public ItemStack.Builder getItem(Player p) {
                        List<String> current = AccessoryManager.getBagIds(sp);
                        if (index >= current.size()) return emptySlotItem();
                        String id = current.get(index);
                        Accessory accessory = AccessoryRegistry.get(id);
                        if (accessory == null) return emptySlotItem();
                        ItemStack built = AccessoryRegistry.buildItemStack(id, p);
                        return ItemStackCreator.appendLore(ItemStackCreator.getFromStack(built), List.of(
                                "",
                                "<yellow>Click to remove from your Accessory Bag!"
                        ));
                    }
                });
            } else {
                set(new GUIClickableItem(i) {
                    @Override
                    public void run(InventoryPreClickEvent click, Player p) {
                        if (p instanceof SkyblockPlayer sb) hintEmptySlot(sb);
                    }

                    @Override
                    public ItemStack.Builder getItem(Player p) {
                        return emptySlotItem();
                    }
                });
            }
        }

        // Bottom control row
        set(new GUIClickableItem(BACK_SLOT) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                if (p instanceof SkyblockPlayer sb) {
                    sb.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f));
                    BagsMenu.open(sb);
                }
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                return ItemStackCreator.getStack("<green>Go Back", Material.ARROW, 1, "<gray>To Your Bags");
            }
        });

        set(new GUIClickableItem(BONUSES_SLOT) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                if (p instanceof SkyblockPlayer sb) sendSummary(sb);
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                List<String> lore = new ArrayList<>();
                lore.add("<gray>Stat bonuses and special effects");
                lore.add("<gray>currently granted by your accessories:");
                lore.add("");
                lore.addAll(bonusLore(sp));
                lore.add("");
                lore.add("<yellow>Click for a chat summary!");
                return ItemStackCreator.getStack("<green>Active Bonuses", Material.BOOK, 1, lore);
            }
        });

        set(new GUIClickableItem(POWER_SLOT) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                if (p instanceof SkyblockPlayer sb) sendPowerSummary(sb);
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                int power = AccessoryManager.getAccessoryPower(sp.getUuid());
                return ItemStackCreator.getStack("<aqua>Accessory Power", Material.NETHER_STAR, 1,
                        "<gray>Accessory Power: <aqua>" + power,
                        "",
                        "<gray>Each unique accessory family in your",
                        "<gray>Accessory Bag grants Accessory Power",
                        "<gray>based on its rarity. Only the highest",
                        "<gray>tier of each family counts.",
                        "",
                        "<yellow>Click for details!");
            }
        });

        set(GUIClickableItem.getCloseItem(CLOSE_SLOT));

        set(new GUIClickableItem(UPGRADE_SLOT) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                if (p instanceof SkyblockPlayer sb) handleUpgrade(sb);
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                AccessoryBagTier current = AccessoryManager.getTier(sp);
                AccessoryBagTier next = current.next();
                int power = AccessoryManager.getAccessoryPower(sp.getUuid());
                List<String> lore = new ArrayList<>();
                lore.add("<gray>Current: <yellow>" + current.displayName());
                lore.add("<gray>Capacity: <white>" + current.slots() + " slots");
                lore.add("<gray>Stored: <white>" + Math.min(AccessoryManager.getBagIds(sp).size(), current.slots())
                        + "/" + current.slots());
                lore.add("");
                if (next == null) {
                    lore.add("<green>Maximum tier reached!");
                } else {
                    lore.add("<gray>Next: <yellow>" + next.displayName());
                    lore.add("<gray>Capacity: <white>" + next.slots() + " slots");
                    lore.add("<gray>Cost: <gold>" + formatCoins(current.costToNext()) + " Coins");
                    lore.add("");
                    lore.add("<yellow>Click to upgrade!");
                }
                return ItemStackCreator.getStack("<gold>Accessory Bag Upgrade", Material.ANVIL, 1, lore);
            }
        });

        set(new GUIClickableItem(INFO_SLOT) {
            @Override
            public void run(InventoryPreClickEvent click, Player p) {
                if (p instanceof SkyblockPlayer sb) {
                    sb.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f));
                    sb.sendMessage(text("<gray>Click an accessory in your inventory to add it, or click one in your bag to remove it."));
                }
            }

            @Override
            public ItemStack.Builder getItem(Player p) {
                int used = Math.min(AccessoryManager.getBagIds(sp).size(), tier.slots());
                return ItemStackCreator.getStack("<gold>Accessory Bag", Material.CHEST, 1,
                        "<gray>Tier: <yellow>" + tier.displayName(),
                        "<gray>Stored: <white>" + used + "/" + tier.slots(),
                        "",
                        "<gray>Click an accessory in your inventory",
                        "<gray>to store it in this bag.",
                        "<gray>Accessories in your inventory also",
                        "<gray>grant their effects while carried.",
                        "",
                        "<dark_gray>Also accessible via /accessories");
            }
        });

        if (getInventory() != null) {
            updateItemStacks(getInventory(), viewer);
        }
    }

    private static ItemStack.Builder emptySlotItem() {
        return ItemStackCreator.getStack("<gray>Empty Accessory Slot", Material.LIGHT_GRAY_STAINED_GLASS_PANE, 1,
                "<gray>Click an accessory in your inventory",
                "<gray>to place it in your Accessory Bag!");
    }

    private static ItemStack.Builder lockedSlotItem() {
        return ItemStackCreator.getStack("<red>Locked Accessory Slot", Material.GRAY_STAINED_GLASS_PANE, 1,
                "<gray>Upgrade your Accessory Bag to unlock",
                "<gray>more accessory slots!");
    }

    private static void clickLockedSlot(SkyblockPlayer sp) {
        sp.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.6f, 1.0f));
        sp.sendMessage(text("<red>This accessory slot is locked! <gray>Upgrade your Accessory Bag with the anvil below."));
    }

    private static void hintEmptySlot(SkyblockPlayer sp) {
        sp.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.6f, 1.2f));
        sp.sendMessage(text("<gray>Click an accessory in your inventory to add it to your Accessory Bag!"));
    }

    private void handleBottomClick(InventoryPreClickEvent event, SkyblockPlayer sp, int rawSlot) {
        PlayerInventory inventory = sp.getInventory();
        ItemStack clicked = event.getClickedItem();
        if ((clicked == null || clicked.isAir()) && rawSlot >= 0 && rawSlot < inventory.getSize()) {
            clicked = inventory.getItemStack(rawSlot);
        }
        if (clicked == null || clicked.isAir()) return;

        String rawId = ItemNBT.getItemId(clicked);
        Accessory accessory = AccessoryRegistry.get(rawId);
        if (accessory == null) return;

        int used = AccessoryManager.getBagIds(sp.getUuid()).size();
        int slots = AccessoryManager.getBagSlots(sp.getUuid());
        if (used >= slots) {
            sp.sendMessage(text("<red>Your Accessory Bag is full! <gray>Upgrade it to store more accessories."));
            sp.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1.0f));
            return;
        }
        if (AccessoryManager.hasInBag(sp.getUuid(), accessory.itemId())) {
            sp.sendMessage(text("<red>You already have that accessory in your Accessory Bag!"));
            sp.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1.0f));
            return;
        }

        int slot = resolveInventorySlot(sp, rawSlot, accessory.itemId(), clicked);
        if (slot < 0) return;
        ItemStack current = inventory.getItemStack(slot);
        if (current == null || current.isAir()) return;

        if (current.amount() > 1) {
            inventory.setItemStack(slot, current.withAmount(current.amount() - 1));
        } else {
            inventory.setItemStack(slot, ItemStack.AIR);
        }

        if (!AccessoryManager.addToBag(sp, accessory.itemId())) {
            // Unexpected failure: put the item back so nothing is lost.
            inventory.addItemStack(current);
            return;
        }

        sp.playSound(Sound.sound(Key.key("entity.item.pickup"), Sound.Source.PLAYER, 0.8f, 1.2f));
        sp.sendMessage(text("<green>Added <white>" + rarityColor(accessory) + accessory.displayName()
                + " <green>to your Accessory Bag!"));
        rebuild(sp);
    }

    private static int resolveInventorySlot(SkyblockPlayer sp, int rawSlot, String itemId, ItemStack clicked) {
        PlayerInventory inventory = sp.getInventory();
        if (rawSlot >= 0 && rawSlot < inventory.getSize()) {
            ItemStack candidate = inventory.getItemStack(rawSlot);
            if (candidate != null && !candidate.isAir() && idMatches(candidate, itemId)) {
                return rawSlot;
            }
        }
        ItemStack[] stacks = inventory.getItemStacks();
        // Prefer an exact stack match (unique accessories carry a UUID tag).
        for (int i = 0; i < stacks.length; i++) {
            ItemStack stack = stacks[i];
            if (stack == null || stack.isAir()) continue;
            if (idMatches(stack, itemId) && stack.equals(clicked)) return i;
        }
        for (int i = 0; i < stacks.length; i++) {
            ItemStack stack = stacks[i];
            if (stack == null || stack.isAir()) continue;
            if (idMatches(stack, itemId)) return i;
        }
        return -1;
    }

    private static boolean idMatches(ItemStack stack, String itemId) {
        String id = ItemNBT.getItemId(stack);
        return id != null && id.equalsIgnoreCase(itemId);
    }

    private void removeAccessory(SkyblockPlayer sp, int index) {
        List<String> ids = AccessoryManager.getBagIds(sp);
        if (index < 0 || index >= ids.size()) return;
        String id = ids.get(index);
        Accessory accessory = AccessoryRegistry.get(id);
        if (accessory == null) return;

        ItemStack stack = AccessoryRegistry.buildItemStack(id, sp);
        if (!sp.getInventory().addItemStack(stack)) {
            sp.sendMessage(text("<red>Your inventory is full!"));
            sp.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1.0f));
            return;
        }
        String removed = AccessoryManager.removeFromBagAt(sp, index);
        if (removed == null) {
            // Should not happen; nothing was removed from the bag.
            return;
        }
        sp.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.1f));
        sp.sendMessage(text("<green>Removed <white>" + rarityColor(accessory) + accessory.displayName()
                + " <green>from your Accessory Bag."));
        rebuild(sp);
    }

    private void handleUpgrade(SkyblockPlayer sp) {
        AccessoryBagTier current = AccessoryManager.getTier(sp);
        AccessoryBagTier next = current.next();
        if (next == null) {
            sp.sendMessage(text("<green>Your Accessory Bag is already at the maximum tier!"));
            sp.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1.0f));
            return;
        }
        double cost = current.costToNext();
        if (sp.getCoins() + 1e-6 < cost) {
            sp.sendMessage(text("<red>Not enough coins! You need <gold>" + formatCoins(cost) + " Coins<red>."));
            sp.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.7f, 1.0f));
            return;
        }
        if (AccessoryManager.upgradeTier(sp)) {
            sp.playSound(Sound.sound(Key.key("entity.player.levelup"), Sound.Source.PLAYER, 0.8f, 1.2f));
            sp.sendMessage(text("<green>Upgraded your Accessory Bag to <yellow>" + next.displayName()
                    + " <gray>(" + next.slots() + " slots)<green>!"));
            rebuild(sp);
        }
    }

    private static String rarityColor(Accessory accessory) {
        return accessory.rarity().getColor();
    }

    private static String formatCoins(double amount) {
        return String.format("%,d", Math.round(amount));
    }

    private static String formatStatValue(Stats stat, double value) {
        String sign = value > 0 ? "+" : "";
        long rounded = Math.round(value);
        return sign + rounded + (stat.getStatIntType() ? "%" : "");
    }

    private static List<String> bonusLore(SkyblockPlayer sp) {
        List<String> lore = new ArrayList<>();
        Map<Stats, Double> bonuses = AccessoryManager.computeBonuses(sp);
        if (bonuses.isEmpty()) {
            lore.add(" <dark_gray>No stat bonuses active.");
        } else {
            for (Map.Entry<Stats, Double> entry : bonuses.entrySet()) {
                Stats stat = entry.getKey();
                double value = entry.getValue();
                if (value == 0) continue;
                lore.add(" <gray>" + stat.getStatFormattedDisplay() + ": "
                        + stat.getStatColor() + formatStatValue(stat, value));
            }
        }

        List<String> effects = new ArrayList<>();
        double undead = AccessoryManager.getUndeadDamageReduction(sp);
        if (undead > 0) {
            effects.add(" <gray>Undead Damage Reduction: <red>-" + (int) Math.round(undead) + "%");
        }
        int intimidation = AccessoryManager.getIntimidationLevel(sp);
        if (intimidation > 0) {
            effects.add(" <gray>Intimidation: <yellow>Level " + intimidation + " mobs ignore you");
        }
        if (AccessoryManager.hasFireImmunity(sp)) {
            effects.add(" <gray>Fire Immunity: <green>Active");
        }
        if (AccessoryManager.hasLavaImmunity(sp)) {
            effects.add(" <gray>Lava Immunity: <green>Active");
        }
        if (AccessoryManager.hasNightVisionCharm(sp)) {
            effects.add(" <gray>Night Vision I: <green>Active");
        }
        int bats = AccessoryManager.getSummonedBats(sp);
        for (Accessory accessory : AccessoryManager.getActiveAccessories(sp)) {
            if (accessory.effect() == AccessoryEffect.BAT_PERSON) {
                int perBat = (int) Math.round(accessory.effectValue() > 0 ? accessory.effectValue() : 2.0);
                effects.add(" <gray>Bat Person: <aqua>+" + perBat + " Defense, Strength, Intelligence <gray>per bat"
                        + (bats > 0 ? " <dark_gray>(" + bats + " summoned)" : ""));
            }
        }
        if (!effects.isEmpty()) {
            lore.add("");
            lore.addAll(effects);
        }
        return lore;
    }

    private static void sendSummary(SkyblockPlayer sp) {
        AccessoryBagTier tier = AccessoryManager.getTier(sp);
        int used = Math.min(AccessoryManager.getBagIds(sp).size(), tier.slots());
        sp.sendMessage(text("<gold><bold>Accessory Bag"));
        sp.sendMessage(text("<gray>Tier: <yellow>" + tier.displayName()
                + " <dark_gray>| <gray>Stored: <white>" + used + "/" + tier.slots()
                + " <dark_gray>| <gray>Accessory Power: <aqua>" + AccessoryManager.getAccessoryPower(sp.getUuid())));
        for (String line : bonusLore(sp)) {
            sp.sendMessage(text(line));
        }
        sp.sendMessage(text("<dark_gray>Accessories in your inventory also work while carried."));
    }

    private static void sendPowerSummary(SkyblockPlayer sp) {
        int power = AccessoryManager.getAccessoryPower(sp.getUuid());
        List<String> bagIds = AccessoryManager.getBagIds(sp);
        sp.sendMessage(text("<aqua>Accessory Power: <white>" + power));
        List<Accessory> active = AccessoryManager.activeAccessories(bagIds);
        if (active.isEmpty()) {
            sp.sendMessage(text(" <dark_gray>No accessories stored in your Accessory Bag."));
            return;
        }
        for (Accessory accessory : active) {
            sp.sendMessage(text(" <gray>" + rarityColor(accessory) + accessory.displayName()
                    + " <dark_gray>(+" + accessory.accessoryPower() + " Accessory Power)"));
        }
    }

    @Override
    public boolean allowHotkeying() {
        return false;
    }

    @Override
    public void onBottomClick(InventoryPreClickEvent e) {
        e.setCancelled(true);
    }
}
