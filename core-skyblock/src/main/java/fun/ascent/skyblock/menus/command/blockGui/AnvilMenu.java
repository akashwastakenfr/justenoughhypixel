package fun.ascent.skyblock.menus.command.blockGui;

import fun.ascent.common.StringUtility;
import fun.ascent.skyblock.enchantment.EnchantmentEffects;
import fun.ascent.skyblock.enchantment.EnchantmentNBT;
import fun.ascent.skyblock.enchantment.EnchantmentRegistry;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.reforge.Reforge;
import fun.ascent.skyblock.item.reforge.ReforgeStoneRegistry;
import fun.ascent.skyblock.item.reforge.RarityStat;
import fun.ascent.skyblock.menus.gui.banker.BankSignGUI;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.skill.SkillRegistry;
import fun.ascent.skyblock.player.skill.SkillType;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.minestom.server.MinecraftServer;
import net.minestom.server.component.DataComponents;
import net.minestom.server.event.inventory.InventoryCloseEvent;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class AnvilMenu {

    private static final int[] UPGRADE_DECO = {11, 12, 20};
    private static final int[] SACRIFICE_DECO = {14, 15, 24};
    private static final int OUTPUT_SLOT = 13;
    private static final int COMBINE_SLOT = 22;
    private static final int UPGRADE_INPUT = 29;
    private static final int SACRIFICE_INPUT = 33;
    private static final int RENAME_SLOT = 40;
    private static final int CLOSE_SLOT = 49;
    private static final int[] BOTTOM_PANES = {45, 46, 47, 48, 50, 51, 52, 53};

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private static Component t(String text) {
        return MM.deserialize(text).decoration(TextDecoration.ITALIC, false);
    }

    private static final ItemStack UPGRADE_PANE_RED = ItemStack.builder(Material.RED_STAINED_GLASS_PANE)
            .customName(t("<gold>Item to Upgrade"))
            .lore(List.of(
                    t("<gray>The item you want to upgrade should"),
                    t("<gray>be placed in the slot on this side.")))
            .build();
    private static final ItemStack UPGRADE_PANE_GREEN = ItemStack.builder(Material.GREEN_STAINED_GLASS_PANE)
            .customName(t("<gold>Item to Upgrade"))
            .lore(List.of(
                    t("<gray>The item you want to upgrade should"),
                    t("<gray>be placed in the slot on this side.")))
            .build();

    private static final ItemStack SACRIFICE_PANE_RED = ItemStack.builder(Material.RED_STAINED_GLASS_PANE)
            .customName(t("<gold>Item to Sacrifice"))
            .lore(List.of(
                    t("<gray>The item you are sacrificing in order"),
                    t("<gray>to upgrade the item on the left"),
                    t("<gray>should be placed in the slot on this side.")))
            .build();
    private static final ItemStack SACRIFICE_PANE_GREEN = ItemStack.builder(Material.GREEN_STAINED_GLASS_PANE)
            .customName(t("<gold>Item to Sacrifice"))
            .lore(List.of(
                    t("<gray>The item you are sacrificing in order"),
                    t("<gray>to upgrade the item on the left"),
                    t("<gray>should be placed in the slot on this side.")))
            .build();

    private static final ItemStack BOTTOM_RED = ItemStack.builder(Material.RED_STAINED_GLASS_PANE)
            .customName(Component.empty()).build();
    private static final ItemStack BOTTOM_GREEN = ItemStack.builder(Material.GREEN_STAINED_GLASS_PANE)
            .customName(Component.empty()).build();

    private static final ItemStack DEFAULT_OUTPUT = ItemStack.builder(Material.BARRIER)
            .customName(t("<red>Anvil"))
            .lore(List.of(
                    t("<gray>Place the target item in the left slot"),
                    t("<gray>and a sacrifice item in the right slot"),
                    t("<gray>to combine them!")))
            .build();

    private static final ItemStack COMBINE_BUTTON = ItemStack.builder(Material.ANVIL)
            .customName(t("<green>Combine Items"))
            .lore(List.of(
                    t("<gray>Combine the items in the slots to the"),
                    t("<gray>left and right below.")))
            .build();

    private static final ItemStack RENAME_BUTTON = ItemStack.builder(Material.NAME_TAG)
            .customName(t("<green>Rename Item"))
            .lore(List.of(
                    t("<gray>Rename the item in the left slot."),
                    t(""),
                    t("<gray>Cost: <green>1 XP Level")))
            .build();

    private static final ItemStack CLOSE_BUTTON = ItemStack.builder(Material.BARRIER)
            .customName(t("<red>Close"))
            .build();

    private static final Map<String, String> REFORGE_ALIASES = Map.ofEntries(
            Map.entry("DIRT_BOTTLE", "DIRTY"),
            Map.entry("JERRY_STONE", "JERRYS"),
            Map.entry("SUSPICIOUS_VIAL", "SUSPICIOUS"),
            Map.entry("DEEP_SEA_ORB", "SUBMERGED"),
            Map.entry("DIAMOND_ATOM", "PERFECT"),
            Map.entry("RARE_DIAMOND", "REINFORCED"),
            Map.entry("END_STONE_GEODE", "HYPER"),
            Map.entry("DRAGON_SCALE", "SPIKED"),
            Map.entry("PREMIUM_FLESH", "UNDEAD"),
            Map.entry("MOLTEN_CUBE", "CUBIC"),
            Map.entry("CANDY_CORN", "CANDIED"),
            Map.entry("GIANT_TOOTH", "GIANT"),
            Map.entry("NECROMANCER_BROOCH", "NECROTIC")
    );

    private final SkyblockPlayer player;
    private Inventory inventory;
    private boolean outputPending;
    private boolean closed;

    private AnvilMenu(SkyblockPlayer player) {
        this.player = player;
    }

    public static void open(SkyblockPlayer player) {
        new AnvilMenu(player).start(ItemStack.AIR, ItemStack.AIR);
    }

    private static void openWith(SkyblockPlayer player, ItemStack upgrade, ItemStack sacrifice) {
        new AnvilMenu(player).start(upgrade == null ? ItemStack.AIR : upgrade,
                sacrifice == null ? ItemStack.AIR : sacrifice);
    }

    private void start(ItemStack preloadedUpgrade, ItemStack preloadedSacrifice) {
        inventory = new Inventory(InventoryType.CHEST_6_ROW, t("<dark_gray>Anvil"));
        fill(inventory);
        inventory.setItemStack(UPGRADE_INPUT, ItemStack.AIR);
        inventory.setItemStack(SACRIFICE_INPUT, ItemStack.AIR);
        setDecoPanes(false, false, false);
        inventory.setItemStack(OUTPUT_SLOT, DEFAULT_OUTPUT);
        inventory.setItemStack(COMBINE_SLOT, COMBINE_BUTTON);
        inventory.setItemStack(RENAME_SLOT, RENAME_BUTTON);
        inventory.setItemStack(CLOSE_SLOT, CLOSE_BUTTON);
        if (preloadedUpgrade != null && !preloadedUpgrade.isAir()) {
            inventory.setItemStack(UPGRADE_INPUT, preloadedUpgrade.withAmount(1));
        }
        if (preloadedSacrifice != null && !preloadedSacrifice.isAir()) {
            inventory.setItemStack(SACRIFICE_INPUT, preloadedSacrifice.withAmount(1));
        }
        updateState();

        inventory.eventNode().addListener(InventoryPreClickEvent.class, this::onPreClick);
        inventory.eventNode().addListener(InventoryCloseEvent.class, this::onClose);
        player.openInventory(inventory);
    }

    private void onPreClick(InventoryPreClickEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer clicker) || clicker != player) return;
        if (event.getInventory() != inventory) return;

        int rawSlot = event.getSlot();
        int size = inventory.getSize();
        if (rawSlot >= size) {
            // Player inventory click. Only intercept shift-clicks; let vanilla handle the rest.
            if (event.getClick() instanceof Click.LeftShift || event.getClick() instanceof Click.RightShift) {
                event.setCancelled(true);
                if (closed) return;
                quickMoveFromPlayer(rawSlot - size);
            }
            return;
        }

        event.setCancelled(true);
        if (closed) return;
        int slot = rawSlot;

        if (slot == UPGRADE_INPUT || slot == SACRIFICE_INPUT) {
            handleInputClick(slot, event.getClick());
            updateState();
            return;
        }
        if (slot == COMBINE_SLOT) {
            if (outputPending) {
                fail("Take the item from the output slot first!");
                return;
            }
            attemptCombine();
            return;
        }
        if (slot == OUTPUT_SLOT) {
            if (outputPending) takeOutput();
            return;
        }
        if (slot == RENAME_SLOT) {
            beginRename();
            return;
        }
        if (slot == CLOSE_SLOT) {
            BlockGuiSupport.play(player, "ui.button.click", 0.7f, 1.1f);
            player.closeInventory();
        }
    }

    private void handleInputClick(int slot, Click click) {
        if (outputPending) {
            fail("Take the item from the output slot first!");
            return;
        }
        PlayerInventory pinv = player.getInventory();
        ItemStack current = inventory.getItemStack(slot);
        ItemStack cursor = pinv.getCursorItem();

        if (click instanceof Click.LeftShift || click instanceof Click.RightShift) {
            if (!current.isAir()) {
                inventory.setItemStack(slot, ItemStack.AIR);
                BlockGuiSupport.giveOrDrop(player, current);
                BlockGuiSupport.play(player, "ui.button.click", 0.5f, 1.1f);
            }
            return;
        }

        if (click instanceof Click.Left) {
            if (cursor.isAir()) {
                if (current.isAir()) return;
                inventory.setItemStack(slot, ItemStack.AIR);
                pinv.setCursorItem(current);
            } else if (current.isAir()) {
                inventory.setItemStack(slot, cursor.withAmount(1));
                pinv.setCursorItem(cursor.amount() <= 1 ? ItemStack.AIR : cursor.withAmount(cursor.amount() - 1));
            } else if (cursor.amount() == 1) {
                inventory.setItemStack(slot, cursor.withAmount(1));
                pinv.setCursorItem(current);
            } else {
                fail("Place one item at a time!");
                return;
            }
            BlockGuiSupport.play(player, "ui.button.click", 0.5f, 1.1f);
            return;
        }

        if (click instanceof Click.Right) {
            if (cursor.isAir()) {
                if (current.isAir()) return;
                inventory.setItemStack(slot, ItemStack.AIR);
                pinv.setCursorItem(current);
            } else if (current.isAir()) {
                inventory.setItemStack(slot, cursor.withAmount(1));
                pinv.setCursorItem(cursor.amount() <= 1 ? ItemStack.AIR : cursor.withAmount(cursor.amount() - 1));
            } else {
                return;
            }
            BlockGuiSupport.play(player, "ui.button.click", 0.5f, 1.1f);
        }
    }

    private void quickMoveFromPlayer(int playerSlot) {
        if (playerSlot < 0 || playerSlot >= 36) return;
        if (outputPending) {
            fail("Take the item from the output slot first!");
            return;
        }
        PlayerInventory pinv = player.getInventory();
        if (!pinv.getCursorItem().isAir()) return;
        ItemStack source = pinv.getItemStack(playerSlot);
        if (source.isAir()) return;
        int targetSlot;
        if (inventory.getItemStack(UPGRADE_INPUT).isAir()) {
            targetSlot = UPGRADE_INPUT;
        } else if (inventory.getItemStack(SACRIFICE_INPUT).isAir()) {
            targetSlot = SACRIFICE_INPUT;
        } else {
            return;
        }
        inventory.setItemStack(targetSlot, source.withAmount(1));
        pinv.setItemStack(playerSlot, source.amount() <= 1 ? ItemStack.AIR : source.withAmount(source.amount() - 1));
        BlockGuiSupport.play(player, "ui.button.click", 0.5f, 1.1f);
        updateState();
    }

    private void updateState() {
        if (closed || inventory == null) return;
        if (outputPending) {
            setDecoPanes(true, true, true);
            return;
        }
        ItemStack upgrade = inventory.getItemStack(UPGRADE_INPUT);
        ItemStack sacrifice = inventory.getItemStack(SACRIFICE_INPUT);
        boolean hasUpgrade = !upgrade.isAir();
        boolean hasSacrifice = !sacrifice.isAir();

        if (!hasUpgrade && !hasSacrifice) {
            inventory.setItemStack(OUTPUT_SLOT, DEFAULT_OUTPUT);
            setDecoPanes(false, false, false);
            return;
        }
        if (!hasUpgrade || !hasSacrifice) {
            inventory.setItemStack(OUTPUT_SLOT, DEFAULT_OUTPUT);
            setDecoPanes(hasUpgrade, hasSacrifice, false);
            return;
        }

        AnvilPlan plan = makePlan(upgrade, sacrifice);
        if (!plan.valid()) {
            inventory.setItemStack(OUTPUT_SLOT, errorOutput(plan.error()));
            setDecoPanes(true, false, false);
            return;
        }
        ItemStack preview = buildResultStack(upgrade, plan.action(), player, true);
        if (preview == null || preview.isAir()) {
            inventory.setItemStack(OUTPUT_SLOT, errorOutput("These items cannot be combined!"));
            setDecoPanes(true, false, false);
            return;
        }
        inventory.setItemStack(OUTPUT_SLOT, appendPlanLore(preview, plan));
        setDecoPanes(true, true, true);
    }

    private ItemStack appendPlanLore(ItemStack preview, AnvilPlan plan) {
        List<Component> lore = new ArrayList<>(preview.get(DataComponents.LORE, List.of()));
        lore.add(t("<dark_gray><bold>--------------------"));
        if (plan.xpCost() <= 0 && plan.coinCost() <= 0) {
            lore.add(t("<green>Cost: <white>Free"));
        } else {
            lore.add(t("<gray>Cost:"));
            if (plan.xpCost() > 0) {
                lore.add(player.getLevel() >= plan.xpCost()
                        ? t("<green>" + plan.xpCost() + " XP Level" + (plan.xpCost() == 1 ? "" : "s"))
                        : t("<red>" + plan.xpCost() + " XP Level" + (plan.xpCost() == 1 ? "" : "s")));
            }
            if (plan.coinCost() > 0) {
                lore.add(player.getCoins() + 0.0001 >= plan.coinCost()
                        ? t("<green>" + String.format("%,d", plan.coinCost()) + " Coins")
                        : t("<red>" + String.format("%,d", plan.coinCost()) + " Coins"));
            }
        }
        boolean canAffordXp = player.getLevel() >= Math.max(0, plan.xpCost());
        boolean canAffordCoins = player.getCoins() + 0.0001 >= Math.max(0, plan.coinCost());
        if (!canAffordXp || !canAffordCoins) {
            lore.add(t("<red>You cannot afford this!"));
        }
        return preview.withLore(lore);
    }

    private ItemStack errorOutput(String reason) {
        List<Component> lore = new ArrayList<>();
        lore.add(t("<gray>This combination cannot be done:"));
        lore.add(t("<red>" + StringUtility.escapeMiniMessage(reason == null ? "These items cannot be combined!" : reason)));
        return ItemStack.builder(Material.BARRIER)
                .customName(t("<red>Cannot Combine Items"))
                .lore(lore)
                .build();
    }

    private void attemptCombine() {
        if (closed || outputPending) return;
        ItemStack upgrade = inventory.getItemStack(UPGRADE_INPUT);
        ItemStack sacrifice = inventory.getItemStack(SACRIFICE_INPUT);
        if (upgrade.isAir() || sacrifice.isAir()) {
            fail("Place an item in both slots to combine them!");
            return;
        }
        AnvilPlan plan = makePlan(upgrade, sacrifice);
        if (!plan.valid()) {
            fail(plan.error());
            updateState();
            return;
        }
        if (player.getLevel() < plan.xpCost()) {
            fail("You need " + (plan.xpCost() - player.getLevel()) + " more Experience Level"
                    + (plan.xpCost() - player.getLevel() == 1 ? "" : "s") + "!");
            updateState();
            return;
        }
        if (player.getCoins() + 0.0001 < plan.coinCost()) {
            fail("You need " + String.format("%,d", (long) Math.ceil(plan.coinCost() - player.getCoins())) + " more Coins!");
            updateState();
            return;
        }

        ItemStack result = buildResultStack(upgrade, plan.action(), player, false);
        if (result == null || result.isAir()) {
            fail("These items cannot be combined!");
            updateState();
            return;
        }

        if (plan.xpCost() > 0) {
            player.setLevel(player.getLevel() - plan.xpCost());
            SkillRegistry.grantXp(player, SkillType.ENCHANTING, EnchantmentEffects.enchantingXpForLevels(plan.xpCost()));
        }
        if (plan.coinCost() > 48) {
            // Reforge coins are a flat fee; keep the normal deduction path for all amounts.
            player.removeCoins(plan.coinCost());
        } else if (plan.coinCost() > 0) {
            player.removeCoins(plan.coinCost());
        }
        inventory.setItemStack(UPGRADE_INPUT, ItemStack.AIR);
        inventory.setItemStack(SACRIFICE_INPUT, ItemStack.AIR);
        outputPending = true;
        inventory.setItemStack(OUTPUT_SLOT, result);
        setDecoPanes(true, true, true);
        BlockGuiSupport.play(player, "block.anvil.use", 1f, 1f);
        if (plan.xpCost() > 0) BlockGuiSupport.play(player, "entity.player.levelup", 0.45f, 1.5f);

        StringBuilder cost = new StringBuilder();
        if (plan.xpCost() > 0) cost.append(plan.xpCost()).append(" XP Level").append(plan.xpCost() == 1 ? "" : "s");
        if (plan.coinCost() > 0) {
            if (!cost.isEmpty()) cost.append(", ");
            cost.append(String.format("%,d", plan.coinCost())).append(" Coins");
        }
        player.sendMessage(t("<green>Combined items!" + (cost.isEmpty() ? "" : " <gray>(-" + cost + ")")));
    }

    private void takeOutput() {
        if (closed || !outputPending) return;
        ItemStack output = inventory.getItemStack(OUTPUT_SLOT);
        if (output.isAir()) {
            outputPending = false;
            matrixReset();
            return;
        }
        PlayerInventory pinv = player.getInventory();
        if (pinv.getCursorItem().isAir()) {
            pinv.setCursorItem(output);
        } else if (!pinv.addItemStack(output)) {
            fail("Your inventory is full!");
            return;
        }
        outputPending = false;
        inventory.setItemStack(OUTPUT_SLOT, DEFAULT_OUTPUT);
        setDecoPanes(false, false, false);
        BlockGuiSupport.play(player, "ui.button.click", 0.6f, 1.2f);
        updateState();
    }

    private void matrixReset() {
        inventory.setItemStack(OUTPUT_SLOT, DEFAULT_OUTPUT);
        setDecoPanes(false, false, false);
        updateState();
    }

    private void beginRename() {
        if (closed) return;
        if (outputPending) {
            fail("Take the item from the output slot first!");
            return;
        }
        ItemStack upgrade = inventory.getItemStack(UPGRADE_INPUT);
        if (upgrade.isAir()) {
            fail("Place the item you want to rename in the left slot!");
            return;
        }
        if (ItemNBT.getItemId(upgrade) == null) {
            fail("You can only rename SkyBlock items!");
            return;
        }
        ItemStack sacrifice = inventory.getItemStack(SACRIFICE_INPUT);
        PlayerInventory pinv = player.getInventory();
        if (!pinv.getCursorItem().isAir()) {
            fail("Empty your cursor before renaming an item!");
            return;
        }
        int upSlot = findEmptyPlayerSlot(pinv);
        if (upSlot < 0) {
            fail("You need an empty inventory slot to rename an item!");
            return;
        }
        int sacSlot = -1;
        if (!sacrifice.isAir()) {
            sacSlot = findEmptyPlayerSlot(pinv, upSlot);
            if (sacSlot < 0) {
                fail("You need an empty inventory slot to rename an item!");
                return;
            }
        }
        final ItemStack upCopy = upgrade;
        final ItemStack sacCopy = sacrifice;
        final int stashUp = upSlot;
        final int stashSac = sacSlot;

        // Move inputs to known player-inventory slots first, so cancelling the sign editor never loses them.
        inventory.setItemStack(UPGRADE_INPUT, ItemStack.AIR);
        inventory.setItemStack(SACRIFICE_INPUT, ItemStack.AIR);
        inventory.setItemStack(OUTPUT_SLOT, DEFAULT_OUTPUT);
        setDecoPanes(false, false, false);
        pinv.setItemStack(stashUp, upCopy);
        if (stashSac >= 0) pinv.setItemStack(stashSac, sacCopy);
        BlockGuiSupport.play(player, "ui.button.click", 0.7f, 1.1f);
        player.closeInventory();

        CompletableFuture<String> future = BankSignGUI.open(player, new String[]{"Enter new name for item", ""});
        future.whenComplete((query, throwable) -> MinecraftServer.getSchedulerManager().scheduleNextTick(() -> {
            if (throwable != null) return; // items are already safely in the player's inventory
            ItemStack foundUp = takeStashed(player, stashUp, upCopy);
            ItemStack foundSac = stashSac >= 0 ? takeStashed(player, stashSac, sacCopy) : ItemStack.AIR;
            if (foundUp == null) {
                if (foundSac != null) BlockGuiSupport.giveOrDrop(player, foundSac);
                player.sendMessage(t("<red>Rename cancelled."));
                open(player);
                return;
            }
            if (foundSac == null) foundSac = ItemStack.AIR;
            String name = query == null ? "" : query.trim();
            if (name.isEmpty()) {
                player.sendMessage(t("<gray>Rename cancelled."));
                openWith(player, foundUp, foundSac);
                return;
            }
            if (name.length() > 32) name = name.substring(0, 32);
            if (player.getLevel() < EnchantingCosts.RENAME_XP_COST) {
                BlockGuiSupport.play(player, "entity.villager.no", 0.7f, 1f);
                player.sendMessage(t("<red>You need <bold>" + EnchantingCosts.RENAME_XP_COST
                        + "</bold> more Experience Level to rename this item!"));
                openWith(player, foundUp, foundSac);
                return;
            }
            player.setLevel(player.getLevel() - EnchantingCosts.RENAME_XP_COST);
            ItemStack renamed = BlockGuiSupport.applyCustomName(foundUp, name);
            player.sendMessage(t("<green>Renamed item to <white>" + StringUtility.escapeMiniMessage(name)
                    + "<green>! <gray>(-" + EnchantingCosts.RENAME_XP_COST + " XP Level)"));
            BlockGuiSupport.play(player, "block.anvil.use", 1f, 1.1f);
            openWith(player, renamed, foundSac);
        }));
    }

    private static int findEmptyPlayerSlot(PlayerInventory pinv, int... skip) {
        int limit = Math.min(36, pinv.getSize());
        for (int slot = 0; slot < limit; slot++) {
            boolean skipped = false;
            for (int s : skip) if (s == slot) skipped = true;
            if (!skipped && pinv.getItemStack(slot).isAir()) return slot;
        }
        return -1;
    }

    private static ItemStack takeStashed(SkyblockPlayer player, int slot, ItemStack expected) {
        PlayerInventory pinv = player.getInventory();
        if (slot >= 0 && slot < Math.min(36, pinv.getSize())) {
            ItemStack current = pinv.getItemStack(slot);
            if (!current.isAir() && current.isSimilar(expected) && current.amount() == expected.amount()) {
                pinv.setItemStack(slot, ItemStack.AIR);
                return current;
            }
        }
        int limit = Math.min(36, pinv.getSize());
        for (int s = 0; s < limit; s++) {
            ItemStack current = pinv.getItemStack(s);
            if (!current.isAir() && current.isSimilar(expected) && current.amount() == expected.amount()) {
                pinv.setItemStack(s, ItemStack.AIR);
                return current;
            }
        }
        return null;
    }

    private void fail(String reason) {
        BlockGuiSupport.play(player, "entity.villager.no", 0.7f, 1f);
        player.sendMessage(t("<red>" + StringUtility.escapeMiniMessage(reason == null ? "You cannot do that!" : reason) + "</red>"));
    }

    // ------------------------------------------------------------------
    // Plan / action model
    // ------------------------------------------------------------------

    private sealed interface AnvilAction permits AnvilAction.CombineEnchants, AnvilAction.Recombobulate,
            AnvilAction.ApplyReforge, AnvilAction.ApplyHotPotato, AnvilAction.ApplyArtOfPeace {
        record CombineEnchants(Map<String, Integer> enchantments, boolean repair, int newDamage) implements AnvilAction {}
        record Recombobulate() implements AnvilAction {}
        record ApplyReforge(Reforge reforge) implements AnvilAction {}
        record ApplyHotPotato() implements AnvilAction {}
        record ApplyArtOfPeace() implements AnvilAction {}
    }

    private record AnvilPlan(AnvilAction action, int xpCost, long coinCost, String error) {
        boolean valid() {
            return error == null && action != null;
        }
    }

    private static AnvilPlan plan(AnvilAction action, int xpCost, long coinCost) {
        return new AnvilPlan(action, Math.max(0, xpCost), Math.max(0, coinCost), null);
    }

    private static AnvilPlan error(String message) {
        return new AnvilPlan(null, 0, 0, message);
    }

    private static boolean isEnchantedBook(ItemStack stack) {
        String id = ItemNBT.getItemId(stack);
        return id != null && id.equalsIgnoreCase("ENCHANTED_BOOK");
    }

    private AnvilPlan makePlan(ItemStack upgrade, ItemStack sacrifice) {
        if (upgrade.amount() > 1 || sacrifice.amount() > 1) {
            return error("Place a single item in each slot!");
        }
        String upgradeId = ItemNBT.getItemId(upgrade);
        if (upgradeId == null || upgradeId.isBlank()) return error("The item in the left slot is not a valid SkyBlock item!");
        SkyblockItem base = ItemRegistry.getItem(upgradeId);
        if (base == null) return error("The item in the left slot is not a valid SkyBlock item!");
        String sacrificeId = ItemNBT.getItemId(sacrifice);
        if (sacrificeId == null || sacrificeId.isBlank()) return error("The item in the right slot is not a valid SkyBlock item!");

        if ("RECOMBOBULATOR_3000".equals(sacrificeId)) {
            if (ItemNBT.isRecombobulated(upgrade)) return error("This item has already been recombobulated!");
            if (base.getRarity().getNextRarity() == null) return error("This item cannot be recombobulated any further!");
            return plan(new AnvilAction.Recombobulate(), 0, 0);
        }

        if ("HOT_POTATO_BOOK".equals(sacrificeId) || "FUMING_POTATO_BOOK".equals(sacrificeId)) {
            ItemType type = base.getItemType();
            if (!type.isArmor() && !type.isWeapon() && type != ItemType.FISHING_ROD) {
                return error("Hot Potato Books can only be applied to Armor, Weapons and Fishing Rods!");
            }
            int count = ItemNBT.getHotPotatoCount(upgrade);
            boolean fuming = "FUMING_POTATO_BOOK".equals(sacrificeId);
            if (!fuming) {
                if (count >= 15) return error("This item cannot be upgraded with Hot Potato Books anymore!");
                if (count >= 10) return error("Use Fuming Potato Books to upgrade this item further!");
            } else {
                if (count < 10) return error("Apply 10 Hot Potato Books before using Fuming Potato Books!");
                if (count >= 15) return error("This item cannot be upgraded with Fuming Potato Books anymore!");
            }
            return plan(new AnvilAction.ApplyHotPotato(), 0, 0);
        }

        if ("THE_ART_OF_PEACE".equals(sacrificeId)) {
            if (!base.getItemType().isArmor()) return error("The Art of Peace can only be applied to Armor!");
            if (ItemNBT.hasArtOfPeace(upgrade)) return error("This item already has The Art of Peace applied!");
            return plan(new AnvilAction.ApplyArtOfPeace(), 0, 0);
        }

        boolean targetIsBook = isEnchantedBook(upgrade) || "ENCHANTED_BOOK".equalsIgnoreCase(upgradeId);
        boolean sacrificeIsBook = isEnchantedBook(sacrifice) || "ENCHANTED_BOOK".equalsIgnoreCase(sacrificeId);
        boolean sameItem = upgradeId.equalsIgnoreCase(sacrificeId);

        if (targetIsBook || sacrificeIsBook || (sameItem && base.isEnchantable())) {
            if (targetIsBook && !sacrificeIsBook) {
                return error("Place another Enchanted Book on the right to combine books!");
            }
            if (sacrificeIsBook && !targetIsBook && !base.isEnchantable()) {
                return error("This item cannot be enchanted!");
            }
            boolean books = targetIsBook && sacrificeIsBook;

            Map<String, Integer> merged = new LinkedHashMap<>(EnchantmentNBT.getEnchantments(upgrade));
            Map<String, Integer> sacrificeEnchants = EnchantmentNBT.getEnchantments(sacrifice);

            boolean repair = false;
            int newDamage = -1;
            if (!books && sameItem) {
                int[] repairResult = computeRepair(upgrade, sacrifice);
                if (repairResult != null) {
                    repair = true;
                    newDamage = repairResult[0];
                }
            }

            if (sacrificeEnchants.isEmpty()) {
                if (books) return error("This Enchanted Book has no enchantments!");
                if (repair) return plan(new AnvilAction.CombineEnchants(merged, true, newDamage), 2, 0);
                if (sameItem) return error("These items cannot be combined!");
            }

            List<EnchantmentRegistry> allowed = targetIsBook ? null : EnchantmentRegistry.forItemType(base.getItemType());
            boolean changed = false;
            int applicable = 0;
            int bookXp = 0;
            for (Map.Entry<String, Integer> entry : sacrificeEnchants.entrySet()) {
                EnchantmentRegistry registry = EnchantmentRegistry.fromKey(entry.getKey());
                if (registry == null) continue;
                if (allowed != null && !allowed.contains(registry)) continue;
                if (!targetIsBook) {
                    for (EnchantmentRegistry conflict : EnchantmentRegistry.conflictsFor(registry)) {
                        if (merged.containsKey(conflict.getKey())) {
                            return error("This item already has a conflicting enchantment: " + conflict.getDisplayName() + "!");
                        }
                    }
                }
                applicable++;
                int maxLevel = registry.getEnchantment().getMaxLevel();
                int existing = merged.getOrDefault(entry.getKey(), 0);
                int sacrificeLevel = Math.max(1, entry.getValue());
                int cap = Math.max(maxLevel, Math.max(existing, sacrificeLevel));
                int combined;
                if (existing <= 0) {
                    combined = sacrificeLevel;
                } else if (existing == sacrificeLevel && existing < cap) {
                    combined = existing + 1;
                } else {
                    combined = Math.max(existing, sacrificeLevel);
                }
                if (combined != existing) {
                    merged.put(entry.getKey(), combined);
                    changed = true;
                }
                int tableCost = EnchantingCosts.xpCost(registry, Math.min(sacrificeLevel, EnchantingCosts.tableMaxLevel(registry)));
                bookXp += tableCost > 0 ? tableCost : 5 * sacrificeLevel;
            }

            if (!changed && !repair) {
                if (sacrificeIsBook && applicable == 0) return error("None of these enchantments can be applied to this item!");
                if (sacrificeIsBook) return error("This item already has those enchantments at the same or higher level!");
                return error("These items cannot be combined!");
            }

            int xpCost;
            if (books) {
                xpCost = 0; // Combining enchanted books is free on Hypixel SkyBlock.
            } else if (sacrificeIsBook) {
                xpCost = Math.max(1, bookXp);
            } else {
                int itemXp = changed ? Math.max(1, bookXp) : 0;
                if (repair) itemXp += 2;
                xpCost = Math.max(1, itemXp);
            }
            return plan(new AnvilAction.CombineEnchants(merged, repair, newDamage), xpCost, 0);
        }

        Reforge reforge = resolveReforge(sacrificeId, base.getItemType());
        if (reforge != null) {
            if (!base.isReforgeable()) return error("This item cannot be reforged!");
            if (!reforge.canApplyTo(base.getItemType())) return error("This Reforge Stone cannot be applied to this item!");
            return plan(new AnvilAction.ApplyReforge(reforge), 0, reforgeStoneCost(sacrificeId));
        }
        if (isReforgeStoneItem(sacrificeId)) {
            if (!base.isReforgeable()) return error("This item cannot be reforged!");
            return error("This Reforge Stone is not compatible with this item!");
        }

        return error("These items cannot be combined!");
    }

    /** @return {newDamage} when the sacrifice repairs the target, otherwise null. */
    private static int[] computeRepair(ItemStack target, ItemStack sacrifice) {
        Integer maxDamage = target.get(DataComponents.MAX_DAMAGE);
        Integer targetDamage = target.get(DataComponents.DAMAGE);
        if (maxDamage == null || targetDamage == null || maxDamage <= 0 || targetDamage <= 0) return null;
        Integer sacrificeDamage = sacrifice.get(DataComponents.DAMAGE);
        int remaining = Math.max(0, maxDamage - (sacrificeDamage == null ? 0 : sacrificeDamage));
        int bonus = (int) Math.floor(maxDamage * 0.12);
        int repaired = Math.max(0, targetDamage - (remaining + bonus));
        if (repaired >= targetDamage) return null;
        return new int[]{repaired};
    }

    private static Reforge resolveReforge(String sacrificeId, ItemType type) {
        Reforge direct = ReforgeStoneRegistry.getReforgeForStone(sacrificeId);
        if (direct != null) return direct;
        String alias = REFORGE_ALIASES.get(sacrificeId.toUpperCase(Locale.ROOT));
        if (alias != null) {
            Reforge byId = Reforge.getById(alias, type);
            if (byId != null && byId.canApplyTo(type)) return byId;
        }
        return null;
    }

    private static boolean isReforgeStoneItem(String itemId) {
        for (ReforgeStoneRegistry entry : ReforgeStoneRegistry.values()) {
            if (entry.name().equals(itemId)) return true;
        }
        if (REFORGE_ALIASES.containsKey(itemId.toUpperCase(Locale.ROOT))) return true;
        SkyblockItem item = ItemRegistry.getItem(itemId);
        return item != null && item.getItemType() == ItemType.REFORGE_STONE;
    }

    private static long reforgeStoneCost(String sacrificeId) {
        SkyblockItem stone = ItemRegistry.getItem(sacrificeId);
        Rarity rarity = stone != null ? stone.getRarity() : Rarity.COMMON;
        return switch (rarity) {
            case COMMON -> 5_000L;
            case UNCOMMON -> 25_000L;
            case RARE -> 100_000L;
            case EPIC -> 250_000L;
            case LEGENDARY -> 500_000L;
            case MYTHIC -> 1_000_000L;
            case DIVINE, ULTIMATE, ADMIN -> 2_000_000L;
            case SPECIAL, VERY_SPECIAL -> 100_000L;
        };
    }

    private static Reforge findReforgeByModifier(String modifier, ItemType itemType) {
        if (modifier == null || modifier.isBlank()) return null;
        for (List<Reforge> list : Reforge.REFORGES.values()) {
            if (list == null) continue;
            for (Reforge r : list) {
                if ((r.getName().equalsIgnoreCase(modifier) || r.getId().equalsIgnoreCase(modifier))
                        && r.canApplyTo(itemType)) {
                    return r;
                }
            }
        }
        return Reforge.getById(modifier.toUpperCase(Locale.ROOT), itemType);
    }

    private ItemStack buildResultStack(ItemStack upgrade, AnvilAction action, SkyblockPlayer player, boolean preview) {
        String id = ItemNBT.getItemId(upgrade);
        if (id == null) return ItemStack.AIR;
        SkyblockItem base = ItemRegistry.getItem(id);
        if (base == null) return ItemStack.AIR;

        boolean recombobulated = ItemNBT.isRecombobulated(upgrade);
        int hotPotatoCount = ItemNBT.getHotPotatoCount(upgrade);
        boolean artOfPeace = ItemNBT.hasArtOfPeace(upgrade);
        String modifier = ItemNBT.getModifier(upgrade);
        Map<String, Integer> enchantments = new LinkedHashMap<>(EnchantmentNBT.getEnchantments(upgrade));
        int newDamage = -1;

        switch (action) {
            case AnvilAction.CombineEnchants(var merged, var repair, var damage) -> {
                enchantments = new LinkedHashMap<>(merged);
                if (repair && damage >= 0) newDamage = damage;
            }
            case AnvilAction.Recombobulate() -> recombobulated = true;
            case AnvilAction.ApplyReforge(var reforge) -> modifier = reforge.getName();
            case AnvilAction.ApplyHotPotato() -> hotPotatoCount += 1;
            case AnvilAction.ApplyArtOfPeace() -> artOfPeace = true;
        }

        SkyblockItem.Builder builder = base.toBuilder()
                .recombobulated(recombobulated)
                .hotPotatoCount(hotPotatoCount)
                .artOfPeace(artOfPeace);
        builder.clearEnchantments();
        for (Map.Entry<String, Integer> entry : enchantments.entrySet()) {
            EnchantmentRegistry registry = EnchantmentRegistry.fromKey(entry.getKey());
            builder.enchantment(registry != null ? registry.getDisplayName() : entry.getKey(), entry.getValue());
        }

        Rarity effectiveRarity = recombobulated && base.getRarity().getNextRarity() != null
                ? base.getRarity().getNextRarity() : base.getRarity();
        if (modifier != null && !modifier.isEmpty()) {
            Reforge reforge = findReforgeByModifier(modifier, base.getItemType());
            if (reforge != null) {
                builder.modifier(reforge.getName()).reforgeLore(reforge.getLoreText());
                for (Map.Entry<Stats, RarityStat> e : reforge.getStats().entrySet()) {
                    builder.reforgeStat(e.getKey(), e.getValue().fromRarity(effectiveRarity));
                }
            } else {
                builder.modifier(modifier);
            }
        }

        ItemStack built = builder.build().buildItemStack(player, preview);
        if (newDamage >= 0) built = built.with(DataComponents.DAMAGE, newDamage);
        built = BlockGuiSupport.preserveItemNbt(upgrade, built);

        String rawCustomName = BlockGuiSupport.rawCustomName(upgrade);
        if (rawCustomName != null && !rawCustomName.isEmpty()) {
            built = built.with(DataComponents.CUSTOM_NAME, BlockGuiSupport.coloredLiteralName(effectiveRarity, rawCustomName));
        }
        return built;
    }

    private void setDecoPanes(boolean upgradeGreen, boolean sacrificeGreen, boolean bottomGreen) {
        for (int slot : UPGRADE_DECO) inventory.setItemStack(slot, upgradeGreen ? UPGRADE_PANE_GREEN : UPGRADE_PANE_RED);
        for (int slot : SACRIFICE_DECO) inventory.setItemStack(slot, sacrificeGreen ? SACRIFICE_PANE_GREEN : SACRIFICE_PANE_RED);
        for (int slot : BOTTOM_PANES) inventory.setItemStack(slot, bottomGreen ? BOTTOM_GREEN : BOTTOM_RED);
    }

    private void returnItem(int slot) {
        ItemStack item = inventory.getItemStack(slot);
        if (!item.isAir()) {
            inventory.setItemStack(slot, ItemStack.AIR);
            BlockGuiSupport.giveOrDrop(player, item);
        }
    }

    private void onClose(InventoryCloseEvent event) {
        if (closed || event.getPlayer() != player) return;
        closed = true;
        if (inventory == null) return;
        returnItem(UPGRADE_INPUT);
        returnItem(SACRIFICE_INPUT);
        if (outputPending) {
            ItemStack output = inventory.getItemStack(OUTPUT_SLOT);
            if (!output.isAir()) {
                inventory.setItemStack(OUTPUT_SLOT, ItemStack.AIR);
                BlockGuiSupport.giveOrDrop(player, output);
            }
            outputPending = false;
        }
        ItemStack cursor = player.getInventory().getCursorItem();
        if (!cursor.isAir()) {
            player.getInventory().setCursorItem(ItemStack.AIR);
            BlockGuiSupport.giveOrDrop(player, cursor);
        }
    }

    private void fill(Inventory inventory) {
        ItemStack filler = ItemStack.builder(Material.GRAY_STAINED_GLASS_PANE)
                .customName(Component.empty()).build();
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItemStack(i, filler);
        }
    }
}
