package fun.ascent.skyblock.menus.command.blockGui;

import fun.ascent.common.StringUtility;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.enchantment.Enchantment;
import fun.ascent.skyblock.enchantment.EnchantmentNBT;
import fun.ascent.skyblock.enchantment.EnchantmentRegistry;
import fun.ascent.skyblock.enchantment.EnchantingItemResolver;
import fun.ascent.skyblock.enchantment.EnchantmentEffects;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.skill.SkillRegistry;
import fun.ascent.skyblock.player.skill.SkillType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Point;
import net.minestom.server.event.inventory.InventoryCloseEvent;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EnchantingTableMenu {

    private static final int ITEM_SLOT = 19;
    private static final int STATUS_SLOT = 23;
    private static final int LABEL_SLOT = 28;
    private static final int BACK_SLOT = 45;
    private static final int BOOKSHELF_SLOT = 48;
    private static final int CLOSE_SLOT = 49;
    private static final int GUIDE_SLOT = 50;
    private static final int NEXT_PAGE_SLOT = 53;

    private static final int[] ENCHANT_LIST_SLOTS = {12, 13, 14, 15, 16, 21, 22, 23, 24, 25, 30, 31, 32, 33, 34};
    private static final int[] LEVEL_SELECT_SLOTS = {21, 22, 23, 24, 25, 30, 31, 32, 33, 34};

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private static final ItemStack FILLER = ItemStackCreator
            .createNamedItemStack(Material.BLACK_STAINED_GLASS_PANE, " ").build();

    private static final ItemStack LABEL_ITEM = ItemStackCreator.getStack(
            "<gold>Enchant Item", Material.ENCHANTING_TABLE, 1,
            List.of(t("<gray>Place the item you want to"), t("<gray>enchant in the slot to the right."))
    ).build();

    private static final ItemStack GUIDE_ITEM = ItemStackCreator.getStack(
            "<green>Enchanting Guide", Material.BOOK, 1,
            List.of(t("<gray>View all available enchantments"), t("<gray>and their effects."))
    ).build();

    private static final ItemStack PLACE_ITEM = ItemStackCreator.getStack(
            "<gray>Place an item!", Material.GRAY_DYE, 1,
            List.of(t("<gray>Put the item you want to"), t("<gray>enchant into the slot to the left."))
    ).build();

    private static final ItemStack INVALID_ITEM = ItemStackCreator.getStack(
            "<red>Invalid Item!", Material.RED_DYE, 1,
            List.of(t("<gray>This item cannot be enchanted."))
    ).build();

    private static final ItemStack BACK_ARROW = ItemStackCreator.getStack(
            "<green>Go Back", Material.ARROW, 1,
            List.of(t("<gray>Return to enchantment list."))
    ).build();

    private static final ItemStack PREV_PAGE_ARROW = ItemStackCreator.getStack(
            "<green>Previous Page", Material.ARROW, 1,
            List.of(t("<gray>View the previous page of enchantments."))
    ).build();

    private static final ItemStack NEXT_PAGE_ARROW = ItemStackCreator.getStack(
            "<green>Next Page", Material.ARROW, 1,
            List.of(t("<gray>View the next page of enchantments."))
    ).build();

    private static final ItemStack CLOSE_BUTTON =
            ItemStackCreator.createNamedItemStack(Material.BARRIER, "<red>Close").build();

    private final SkyblockPlayer player;
    private final int bookshelfPower;
    private Inventory inventory;
    private EnchantmentRegistry selectedEnchantment;
    private int page;
    private boolean closed;

    private EnchantingTableMenu(SkyblockPlayer player, int bookshelfPower) {
        this.player = player;
        this.bookshelfPower = EnchantingCosts.clampBookshelfPower(bookshelfPower);
    }

    private static Component t(String s) {
        return MM.deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    public static void open(SkyblockPlayer player, Instance instance, Point tablePos) {
        int power = computeBookshelfPower(instance, tablePos);
        open(player, power);
    }

    public static void open(SkyblockPlayer player, int bookshelfPower) {
        new EnchantingTableMenu(player, bookshelfPower).init();
    }

    public static int computeBookshelfPower(Instance instance, Point pos) {
        if (instance == null || pos == null) return 0;
        int power = 0;
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = -2; z <= 2; z++) {
                    if (x == 0 && z == 0) continue; // the enchanting table column itself
                    Block block = instance.getBlock(pos.blockX() + x, pos.blockY() + y, pos.blockZ() + z);
                    if (block == null) continue;
                    if (block == Block.BOOKSHELF) {
                        power += 1;
                    } else if (block.name().toLowerCase(Locale.ROOT).contains("enchanted_bookshelf")) {
                        power += 15;
                    }
                }
            }
        }
        return EnchantingCosts.clampBookshelfPower(power);
    }

    private void init() {
        buildInventory();
        player.openInventory(inventory);
    }

    private void buildInventory() {
        inventory = new Inventory(InventoryType.CHEST_6_ROW, titleComponent());
        fill();
        placeStaticItems();
        inventory.setItemStack(ITEM_SLOT, ItemStack.AIR);
        refresh();
        inventory.eventNode().addListener(InventoryPreClickEvent.class, this::onPreClick);
        inventory.eventNode().addListener(InventoryCloseEvent.class, this::onClose);
    }

    private Component titleComponent() {
        return selectedEnchantment == null
                ? t("<dark_gray>Enchanting Table")
                : t("<dark_gray>Enchanting Table - " + selectedEnchantment.getDisplayName());
    }

    private void fill() {
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItemStack(i, FILLER);
        }
    }

    private void placeStaticItems() {
        inventory.setItemStack(LABEL_SLOT, LABEL_ITEM);
        inventory.setItemStack(CLOSE_SLOT, CLOSE_BUTTON);
        inventory.setItemStack(GUIDE_SLOT, GUIDE_ITEM);
        inventory.setItemStack(BOOKSHELF_SLOT, bookshelfItem());
    }

    private ItemStack bookshelfItem() {
        return ItemStackCreator.getStack(
                "<green>Bookshelf Power", Material.BOOKSHELF, 1,
                List.of(
                        t("<gray>Bookshelf Power: <green>" + bookshelfPower + "<dark_gray>/" + EnchantingCosts.MAX_BOOKSHELF_POWER),
                        t(""),
                        t("<gray>Surround the enchanting table"),
                        t("<gray>with bookshelves to increase power.")
                )
        ).build();
    }

    private ItemStack currentItem() {
        return inventory.getItemStack(ITEM_SLOT);
    }

    private List<EnchantmentRegistry> availableFor(ItemStack item) {
        SkyblockItem template = EnchantingItemResolver.resolve(item);
        if (template == null) return List.of();
        return EnchantmentRegistry.forItemType(template.getItemType()).stream()
                .filter(EnchantingCosts::isTableObtainable)
                .toList();
    }

    private boolean isValidInput(ItemStack item) {
        if (item == null || item.isAir() || item.amount() > 1) return false;
        SkyblockItem template = EnchantingItemResolver.resolve(item);
        return template != null && template.isEnchantable();
    }

    private void refresh() {
        if (closed || inventory == null) return;
        clearSlots(ENCHANT_LIST_SLOTS);
        inventory.setItemStack(BACK_SLOT, FILLER);
        inventory.setItemStack(NEXT_PAGE_SLOT, FILLER);

        ItemStack item = currentItem();
        if (item.isAir()) {
            selectedEnchantment = null;
            page = 0;
            inventory.setTitle(titleComponent());
            inventory.setItemStack(STATUS_SLOT, PLACE_ITEM);
            return;
        }

        if (!isValidInput(item)) {
            selectedEnchantment = null;
            page = 0;
            inventory.setTitle(titleComponent());
            inventory.setItemStack(STATUS_SLOT, INVALID_ITEM);
            return;
        }

        List<EnchantmentRegistry> available = availableFor(item);
        if (available.isEmpty()) {
            selectedEnchantment = null;
            page = 0;
            inventory.setTitle(titleComponent());
            inventory.setItemStack(STATUS_SLOT, INVALID_ITEM);
            return;
        }

        if (selectedEnchantment != null && !available.contains(selectedEnchantment)) {
            selectedEnchantment = null;
        }
        inventory.setTitle(titleComponent());
        inventory.setItemStack(STATUS_SLOT, FILLER);

        if (selectedEnchantment == null) {
            showEnchantmentList(available, item);
        } else {
            showLevelSelector(item);
        }
    }

    private void showEnchantmentList(List<EnchantmentRegistry> available, ItemStack item) {
        int totalPages = Math.max(1, (available.size() + ENCHANT_LIST_SLOTS.length - 1) / ENCHANT_LIST_SLOTS.length);
        page = Math.max(0, Math.min(page, totalPages - 1));
        if (page > 0) inventory.setItemStack(BACK_SLOT, PREV_PAGE_ARROW);
        if (page < totalPages - 1) inventory.setItemStack(NEXT_PAGE_SLOT, NEXT_PAGE_ARROW);

        int start = page * ENCHANT_LIST_SLOTS.length;
        for (int i = 0; i < ENCHANT_LIST_SLOTS.length; i++) {
            int index = start + i;
            if (index >= available.size()) break;
            inventory.setItemStack(ENCHANT_LIST_SLOTS[i], enchantmentBookItem(available.get(index), item));
        }
    }

    private ItemStack enchantmentBookItem(EnchantmentRegistry reg, ItemStack item) {
        Enchantment ench = reg.getEnchantment();
        int currentLevel = EnchantmentNBT.getEnchantmentLevel(item, reg);
        int requirement = EnchantingCosts.bookshelfRequirement(reg);
        boolean unlocked = bookshelfPower >= requirement;

        List<Component> lore = new ArrayList<>();
        StringUtility.splitByWordAndLength(ench.getDescription(Math.max(1, ench.getMinLevel())), 30)
                .forEach(line -> lore.add(t("<gray>" + line)));
        lore.add(t(""));

        if (currentLevel > 0) {
            lore.add(t("<green>  " + reg.getDisplayName() + " " + StringUtility.getAsRomanNumeral(currentLevel) + " <bold>Applied"));
        } else {
            lore.add(t("<red>  " + reg.getDisplayName() + " <bold>Missing"));
        }

        lore.add(t(""));
        if (unlocked) {
            lore.add(t("<yellow>Click to view levels!"));
        } else {
            lore.add(t("<red>Requires <bold>" + requirement + "</bold> Bookshelf Power"));
            lore.add(t("<dark_gray>Your power: " + bookshelfPower));
        }

        return ItemStackCreator.getStack("<green>" + reg.getDisplayName(), Material.ENCHANTED_BOOK, 60, lore).build();
    }

    private void showLevelSelector(ItemStack item) {
        inventory.setItemStack(BACK_SLOT, BACK_ARROW);

        Enchantment ench = selectedEnchantment.getEnchantment();
        int currentLevel = EnchantmentNBT.getEnchantmentLevel(item, selectedEnchantment);
        int minLevel = ench.getMinLevel();
        int maxLevel = EnchantingCosts.tableMaxLevel(selectedEnchantment);

        for (int level = minLevel, idx = 0; level <= maxLevel && idx < LEVEL_SELECT_SLOTS.length; level++, idx++) {
            int cost = EnchantingCosts.xpCost(selectedEnchantment, level);
            if (cost < 0) continue;
            inventory.setItemStack(LEVEL_SELECT_SLOTS[idx], levelItem(level, cost, currentLevel));
        }
    }

    private ItemStack levelItem(int level, int cost, int currentLevel) {
        Enchantment ench = selectedEnchantment.getEnchantment();
        List<Component> lore = new ArrayList<>();
        StringUtility.splitByWordAndLength(ench.getDescription(level), 30)
                .forEach(line -> lore.add(t("<gray>" + line)));
        lore.add(t(""));

        if (currentLevel > level) {
            lore.add(t("<gray>Cost:"));
            lore.add(player.getLevel() >= cost ? t("<green>" + cost + " XP Levels") : t("<red>" + cost + " XP Levels"));
            lore.add(t(""));
            lore.add(t("<red>Higher level already present."));
            return ItemStackCreator.getStack(
                    "<blue>" + selectedEnchantment.getDisplayName() + " " + StringUtility.getAsRomanNumeral(level),
                    Material.GRAY_DYE, 1, lore
            ).build();
        }

        boolean removing = currentLevel == level;
        boolean canAffordXp = player.getLevel() >= cost;
        int lapis = removing ? 0 : EnchantingCosts.lapisCost(level);
        int haveLapis = lapis > 0 ? BlockGuiSupport.countMaterial(player, Material.LAPIS_LAZULI) : 0;
        boolean canAffordLapis = lapis <= 0 || haveLapis >= lapis;

        if (removing) {
            lore.add(t("<green>Already applied"));
            lore.add(t(""));
        }
        lore.add(t("<gray>Cost:"));
        lore.add(canAffordXp ? t("<green>" + cost + " XP Levels") : t("<red>" + cost + " XP Levels"));
        if (lapis > 0) {
            lore.add(canAffordLapis
                    ? t("<green>" + lapis + " Lapis Lazuli")
                    : t("<red>" + lapis + " Lapis Lazuli <gray>(you have " + haveLapis + ")"));
        }
        lore.add(t(""));

        if (!canAffordXp) {
            lore.add(t("<red>Insufficient XP levels!"));
        } else if (!canAffordLapis) {
            lore.add(t("<red>Insufficient Lapis Lazuli!"));
        } else {
            lore.add(removing ? t("<yellow>Click to remove!") : t("<yellow>Click to enchant!"));
        }

        return ItemStackCreator.getStack(
                "<blue>" + selectedEnchantment.getDisplayName() + " " + StringUtility.getAsRomanNumeral(level),
                Material.ENCHANTED_BOOK, 1, lore
        ).build();
    }

    private void onPreClick(InventoryPreClickEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer clicker) || !clicker.equals(player)) return;
        if (event.getInventory() != inventory) return;

        int rawSlot = event.getSlot();
        int size = inventory.getSize();

        if (rawSlot >= size) {
            // Click in the player's own inventory: only intercept shift-clicks into the item slot.
            if (event.getClick() instanceof Click.LeftShift || event.getClick() instanceof Click.RightShift) {
                event.setCancelled(true);
                if (closed) return;
                quickMoveToInput(rawSlot - size);
            }
            return;
        }

        event.setCancelled(true);
        if (closed) return;
        int slot = rawSlot;

        if (slot == ITEM_SLOT) {
            handleItemSlotClick(event.getClick());
            return;
        }
        if (slot == CLOSE_SLOT) {
            BlockGuiSupport.play(player, "ui.button.click", 0.7f, 1.1f);
            player.closeInventory();
            return;
        }
        if (slot == BACK_SLOT) {
            if (selectedEnchantment != null) {
                selectedEnchantment = null;
                BlockGuiSupport.play(player, "ui.button.click", 0.7f, 1.1f);
                refresh();
            } else if (page > 0) {
                page--;
                BlockGuiSupport.play(player, "ui.button.click", 0.7f, 1.1f);
                refresh();
            }
            return;
        }
        if (slot == NEXT_PAGE_SLOT && selectedEnchantment == null) {
            page++;
            BlockGuiSupport.play(player, "ui.button.click", 0.7f, 1.1f);
            refresh();
            return;
        }
        if (slot == GUIDE_SLOT) {
            BlockGuiSupport.play(player, "ui.button.click", 0.6f, 1.2f);
            player.sendMessage(t("<gray>Place an item in the slot to view every enchantment available for it. " +
                    "Your Bookshelf Power is <green>" + bookshelfPower + "</green> (max " + EnchantingCosts.MAX_BOOKSHELF_POWER + ")."));
            return;
        }

        if (selectedEnchantment == null) {
            handleEnchantListClick(slot);
        } else {
            handleLevelClick(slot);
        }
    }

    private void handleItemSlotClick(Click click) {
        PlayerInventory pinv = player.getInventory();
        ItemStack current = inventory.getItemStack(ITEM_SLOT);
        ItemStack cursor = pinv.getCursorItem();

        if (click instanceof Click.LeftShift || click instanceof Click.RightShift) {
            if (!current.isAir()) {
                inventory.setItemStack(ITEM_SLOT, ItemStack.AIR);
                BlockGuiSupport.giveOrDrop(player, current);
                BlockGuiSupport.play(player, "ui.button.click", 0.5f, 1.1f);
                refreshNextTick();
            }
            return;
        }

        if (click instanceof Click.Left) {
            if (cursor.isAir()) {
                if (current.isAir()) return;
                inventory.setItemStack(ITEM_SLOT, ItemStack.AIR);
                pinv.setCursorItem(current);
            } else if (current.isAir()) {
                inventory.setItemStack(ITEM_SLOT, cursor);
                pinv.setCursorItem(ItemStack.AIR);
            } else if (current.isSimilar(cursor)) {
                int max = current.material().maxStackSize();
                int move = Math.min(cursor.amount(), max - current.amount());
                if (move > 0) {
                    inventory.setItemStack(ITEM_SLOT, current.withAmount(current.amount() + move));
                    int left = cursor.amount() - move;
                    pinv.setCursorItem(left <= 0 ? ItemStack.AIR : cursor.withAmount(left));
                }
            } else {
                inventory.setItemStack(ITEM_SLOT, cursor);
                pinv.setCursorItem(current);
            }
            BlockGuiSupport.play(player, "ui.button.click", 0.5f, 1.1f);
            refreshNextTick();
            return;
        }

        if (click instanceof Click.Right) {
            if (cursor.isAir()) {
                if (current.isAir()) return;
                int take = (current.amount() + 1) / 2;
                inventory.setItemStack(ITEM_SLOT, current.amount() - take <= 0 ? ItemStack.AIR : current.withAmount(current.amount() - take));
                pinv.setCursorItem(current.withAmount(take));
            } else if (current.isAir()) {
                inventory.setItemStack(ITEM_SLOT, cursor.withAmount(1));
                pinv.setCursorItem(cursor.amount() <= 1 ? ItemStack.AIR : cursor.withAmount(cursor.amount() - 1));
            } else if (current.isSimilar(cursor) && current.amount() < current.material().maxStackSize()) {
                inventory.setItemStack(ITEM_SLOT, current.withAmount(current.amount() + 1));
                pinv.setCursorItem(cursor.amount() <= 1 ? ItemStack.AIR : cursor.withAmount(cursor.amount() - 1));
            } else {
                return;
            }
            BlockGuiSupport.play(player, "ui.button.click", 0.5f, 1.1f);
            refreshNextTick();
        }
    }

    private void quickMoveToInput(int playerSlot) {
        if (playerSlot < 0 || playerSlot >= 36) return;
        PlayerInventory pinv = player.getInventory();
        if (!pinv.getCursorItem().isAir()) return;
        if (!inventory.getItemStack(ITEM_SLOT).isAir()) return;
        ItemStack source = pinv.getItemStack(playerSlot);
        if (source.isAir()) return;
        pinv.setItemStack(playerSlot, ItemStack.AIR);
        inventory.setItemStack(ITEM_SLOT, source);
        BlockGuiSupport.play(player, "ui.button.click", 0.5f, 1.1f);
        refreshNextTick();
    }

    private void refreshNextTick() {
        MinecraftServer.getSchedulerManager().scheduleNextTick(() -> {
            if (!closed) refresh();
        });
    }

    private void handleEnchantListClick(int slot) {
        int slotIndex = -1;
        for (int i = 0; i < ENCHANT_LIST_SLOTS.length; i++) {
            if (ENCHANT_LIST_SLOTS[i] == slot) {
                slotIndex = i;
                break;
            }
        }
        if (slotIndex < 0) return;
        ItemStack item = currentItem();
        if (!isValidInput(item)) return;
        List<EnchantmentRegistry> available = availableFor(item);
        int index = page * ENCHANT_LIST_SLOTS.length + slotIndex;
        if (index < 0 || index >= available.size()) return;
        EnchantmentRegistry clicked = available.get(index);
        int req = EnchantingCosts.bookshelfRequirement(clicked);
        if (bookshelfPower < req) {
            BlockGuiSupport.play(player, "entity.villager.no", 0.7f, 1f);
            player.sendMessage(t("<red>You need a Bookshelf Power of <bold>" + req
                    + "</bold> to unlock " + clicked.getDisplayName() + "!</red>"));
            return;
        }
        selectedEnchantment = clicked;
        BlockGuiSupport.play(player, "ui.button.click", 0.7f, 1.2f);
        refresh();
    }

    private void handleLevelClick(int slot) {
        if (selectedEnchantment == null) return;
        ItemStack item = currentItem();
        if (item.isAir() || !isValidInput(item)) {
            selectedEnchantment = null;
            refresh();
            return;
        }
        Enchantment ench = selectedEnchantment.getEnchantment();
        int minLevel = ench.getMinLevel();
        int maxLevel = EnchantingCosts.tableMaxLevel(selectedEnchantment);

        int slotIndex = -1;
        for (int i = 0; i < LEVEL_SELECT_SLOTS.length; i++) {
            if (LEVEL_SELECT_SLOTS[i] == slot) {
                slotIndex = i;
                break;
            }
        }
        if (slotIndex < 0) return;
        int level = minLevel + slotIndex;
        if (level > maxLevel) return;
        int cost = EnchantingCosts.xpCost(selectedEnchantment, level);
        if (cost < 0) return;

        int currentLevel = EnchantmentNBT.getEnchantmentLevel(item, selectedEnchantment);
        if (currentLevel > level) {
            BlockGuiSupport.play(player, "entity.villager.no", 0.6f, 1f);
            player.sendMessage(t("<red>A higher level of this enchantment is already present!"));
            return;
        }

        boolean removing = currentLevel == level;
        if (player.getLevel() < cost) {
            BlockGuiSupport.play(player, "entity.villager.no", 0.7f, 1f);
            player.sendMessage(t("<red>You need <bold>" + cost + "</bold> XP levels to do this!"));
            return;
        }

        int lapis = removing ? 0 : EnchantingCosts.lapisCost(level);
        if (!removing && BlockGuiSupport.countMaterial(player, Material.LAPIS_LAZULI) < lapis) {
            BlockGuiSupport.play(player, "entity.villager.no", 0.7f, 1f);
            player.sendMessage(t("<red>You need <bold>" + lapis + "</bold> Lapis Lazuli to enchant this item!"));
            return;
        }

        ItemStack result = removing
                ? EnchantmentNBT.removeEnchantment(item, player, selectedEnchantment)
                : EnchantmentNBT.applyEnchantment(item, player, selectedEnchantment, level);
        if (result == null || result.isAir()) {
            BlockGuiSupport.play(player, "entity.villager.no", 0.7f, 1f);
            player.sendMessage(t("<red>This item cannot be enchanted!"));
            return;
        }
        result = BlockGuiSupport.preserveItemNbt(item, result);

        player.setLevel(player.getLevel() - cost);
        SkillRegistry.grantXp(player, SkillType.ENCHANTING, EnchantmentEffects.enchantingXpForLevels(cost));
        boolean paidLapis = removing || BlockGuiSupport.removeMaterial(player, Material.LAPIS_LAZULI, lapis);
        inventory.setItemStack(ITEM_SLOT, result);

        if (removing) {
            BlockGuiSupport.play(player, "block.enchantment_table.use", 0.8f, 0.8f);
            player.sendMessage(t("<green>Removed <blue>" + selectedEnchantment.getDisplayName()
                    + "<green> from your item!"));
        } else {
            BlockGuiSupport.play(player, "block.enchantment_table.use", 1.0f, 1.0f);
            BlockGuiSupport.play(player, "entity.player.levelup", 0.5f, 1.4f);
            String lapisNote = paidLapis && lapis > 0 ? " <gray>(-" + lapis + " Lapis, -" + cost + " XP Levels)" : " <gray>(-" + cost + " XP Levels)";
            player.sendMessage(t("<green>Applied <blue>" + selectedEnchantment.getDisplayName() + " "
                    + StringUtility.getAsRomanNumeral(level) + "<green> to your item!" + lapisNote));
        }
        refresh();
    }

    private void onClose(InventoryCloseEvent event) {
        if (closed || event.getPlayer() != player) return;
        closed = true;
        if (inventory == null) return;
        ItemStack item = inventory.getItemStack(ITEM_SLOT);
        if (!item.isAir()) {
            inventory.setItemStack(ITEM_SLOT, ItemStack.AIR);
            BlockGuiSupport.giveOrDrop(player, item);
        }
        ItemStack cursor = player.getInventory().getCursorItem();
        if (!cursor.isAir()) {
            player.getInventory().setCursorItem(ItemStack.AIR);
            BlockGuiSupport.giveOrDrop(player, cursor);
        }
    }

    private void clearSlots(int[] slots) {
        for (int s : slots) {
            if (s != ITEM_SLOT) {
                inventory.setItemStack(s, FILLER);
            }
        }
    }
}
