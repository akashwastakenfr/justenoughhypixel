package fun.ascent.skyblock.brewing;

import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.skill.SkillRegistry;
import fun.ascent.skyblock.player.skill.SkillType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.MinecraftServer;
import net.minestom.server.event.inventory.InventoryClickEvent;
import net.minestom.server.event.inventory.InventoryCloseEvent;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.timer.ExecutionType;
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

/**
 * Custom Brewing Stand menu: 3 potion slots, ingredient slot, fuel slot,
 * live progress indicator, guide and test-item buttons.
 */
public final class BrewingMenu {

    public static final int[] POTION_SLOTS = {20, 22, 24};
    public static final int FUEL_SLOT = 30;
    public static final int INGREDIENT_SLOT = 31;
    public static final int PROGRESS_SLOT = 32;
    public static final int LABEL_SLOT = 13;
    public static final int GUIDE_SLOT = 45;
    public static final int WATER_SLOT = 47;
    public static final int CLOSE_SLOT = 49;
    public static final int KIT_SLOT = 51;
    public static final int AWKWARD_SLOT = 53;
    public static final int INVENTORY_SIZE = 54;

    private record BrewEntry(PotionState input, PotionState output) {}

    private final SkyblockPlayer player;
    private final Inventory inventory;
    private final Map<Integer, BrewEntry> pending = new LinkedHashMap<>();
    private boolean brewing;
    private long brewStart;
    private long brewEnd;
    private String activeIngredientName = "";
    private Task tickerTask;
    private boolean cleanedUp;

    private BrewingMenu(SkyblockPlayer player) {
        this.player = player;
        this.inventory = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Brewing Stand"));
    }

    public static void open(SkyblockPlayer player) {
        if (player == null) return;
        BrewingManager.ensureInit();
        new BrewingMenu(player).init();
    }

    private void init() {
        fill();
        inventory.setItemStack(LABEL_SLOT, BrewingItems.icon(Material.BREWING_STAND, "<gold>Brewing Stand",
                "<gray>Place up to <white>3 potions <gray>in the empty slots.",
                "<gray>Fuel slot (left): <gold>Blaze Powder",
                "<gray>Ingredient slot (middle): ingredient",
                "",
                "<gray>Base: <blue>Water Bottle <gray>+ <yellow>Nether Wart",
                "<gray>= <aqua>Awkward Potion"));
        inventory.setItemStack(GUIDE_SLOT, BrewingItems.icon(Material.BOOK, "<green>Brewing Guide",
                "<gray>Click to list all potion recipes",
                "<gray>and modifiers in chat."));
        inventory.setItemStack(WATER_SLOT, BrewingItems.icon(Material.POTION, "<aqua>Water Bottles <gray>(Click)",
                "<gray>Gives <white>3 Water Bottles<gray> for testing."));
        inventory.setItemStack(CLOSE_SLOT, BrewingItems.icon(Material.BARRIER, "<red>Close",
                "<gray>Return items and close."));
        inventory.setItemStack(KIT_SLOT, BrewingItems.icon(Material.BREWING_STAND, "<green>Brewing Kit <gray>(Click)",
                "<gray>Gives water bottles, ingredients,",
                "<gray>fuel and modifiers for testing."));
        inventory.setItemStack(AWKWARD_SLOT, BrewingItems.icon(Material.POTION, "<aqua>Awkward Potions <gray>(Click)",
                "<gray>Gives <white>3 Awkward Potions<gray> for testing."));
        // Storage slots start empty.
        for (int slot : POTION_SLOTS) inventory.setItemStack(slot, ItemStack.AIR);
        inventory.setItemStack(FUEL_SLOT, ItemStack.AIR);
        inventory.setItemStack(INGREDIENT_SLOT, ItemStack.AIR);
        updateIdle("Place potions, an ingredient and Blaze Powder.");

        inventory.eventNode().addListener(InventoryPreClickEvent.class, this::onPreClick);
        inventory.eventNode().addListener(InventoryClickEvent.class, event -> {
            if (cleanedUp) return;
            MinecraftServer.getSchedulerManager().scheduleNextTick(this::refresh);
        });
        inventory.eventNode().addListener(InventoryCloseEvent.class, event -> cleanup());

        player.openInventory(inventory);
    }

    private void fill() {
        ItemStack filler = ItemStack.builder(Material.BLACK_STAINED_GLASS_PANE)
                .customName(Component.empty()).build();
        for (int i = 0; i < inventory.getSize(); i++) inventory.setItemStack(i, filler);
    }

    private boolean isInteractiveSlot(int slot) {
        if (slot == FUEL_SLOT || slot == INGREDIENT_SLOT) return true;
        for (int potionSlot : POTION_SLOTS) if (slot == potionSlot) return true;
        return false;
    }

    private static boolean isShiftClick(Click click) {
        return click instanceof Click.LeftShift || click instanceof Click.RightShift;
    }

    private void onPreClick(InventoryPreClickEvent event) {
        if (cleanedUp) return;
        int slot = event.getSlot();
        if (slot >= inventory.getSize()) {
            // Shift-clicking from the player inventory could land in protected slots: block it.
            if (isShiftClick(event.getClick())) event.setCancelled(true);
            return;
        }
        if (slot < 0) {
            event.setCancelled(true);
            return;
        }
        if (isInteractiveSlot(slot)) return;

        event.setCancelled(true);
        if (slot == GUIDE_SLOT) {
            MinecraftServer.getSchedulerManager().scheduleNextTick(() -> sendRecipes());
        } else if (slot == WATER_SLOT) {
            MinecraftServer.getSchedulerManager().scheduleNextTick(() -> giveWaterBottles());
        } else if (slot == AWKWARD_SLOT) {
            MinecraftServer.getSchedulerManager().scheduleNextTick(() -> giveAwkwardPotions());
        } else if (slot == KIT_SLOT) {
            MinecraftServer.getSchedulerManager().scheduleNextTick(() -> giveKit());
        } else if (slot == CLOSE_SLOT) {
            MinecraftServer.getSchedulerManager().scheduleNextTick(player::closeInventory);
        }
    }

    private void sendRecipes() {
        player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 0.8f, 1.2f));
        BrewingManager.sendRecipeGuide(player);
    }

    private void giveWaterBottles() {
        BrewingManager.giveWaterBottles(player);
        player.sendMessage(text("<green>Gave <white>3 Water Bottles<green>."));
    }

    private void giveAwkwardPotions() {
        BrewingManager.giveAwkwardPotions(player);
        player.sendMessage(text("<green>Gave <white>3 Awkward Potions<green>."));
    }

    private void giveKit() {
        BrewingManager.giveBrewingKit(player);
    }

    // ------------------------------------------------------------------
    // Brewing state
    // ------------------------------------------------------------------

    private void refresh() {
        if (cleanedUp) return;
        if (brewing) {
            boolean anyValid = false;
            for (Map.Entry<Integer, BrewEntry> entry : pending.entrySet()) {
                PotionState cur = BrewingItems.getState(inventory.getItemStack(entry.getKey()));
                if (cur != null && cur.equals(entry.getValue().input())) {
                    anyValid = true;
                    break;
                }
            }
            if (!anyValid) {
                cancelTicker();
                brewing = false;
                pending.clear();
                updateIdle("<red>Brewing cancelled - potions removed.");
            } else {
                updateProgressIndicator();
            }
            return;
        }
        tryStartOrShowIdle();
    }

    private void tryStartOrShowIdle() {
        if (brewing || cleanedUp) return;
        ItemStack ingredientStack = inventory.getItemStack(INGREDIENT_SLOT);
        if (ingredientStack.isAir()) {
            updateIdle("Place an ingredient in the middle slot.");
            return;
        }
        Material ingredientMat = ingredientStack.material();
        String ingredientId = ItemNBT.getItemId(ingredientStack);

        Map<Integer, BrewEntry> entries = new LinkedHashMap<>();
        for (int slot : POTION_SLOTS) {
            PotionState in = BrewingItems.getState(inventory.getItemStack(slot));
            if (in == null) continue;
            PotionState out = BrewingRecipes.resolve(in, ingredientMat, ingredientId);
            if (out != null) entries.put(slot, new BrewEntry(in, out));
        }
        if (entries.isEmpty()) {
            updateIdle("This ingredient cannot be brewed with these potions.");
            return;
        }
        ItemStack fuelStack = inventory.getItemStack(FUEL_SLOT);
        if (fuelStack.isAir() || !BrewingRecipes.isFuel(fuelStack.material())) {
            updateIdle("Add <gold>Blaze Powder <gray>to the fuel slot.");
            return;
        }
        startBrew(entries, ingredientMat, ingredientId);
    }

    private void startBrew(Map<Integer, BrewEntry> entries, Material ingredientMat, String ingredientId) {
        consumeOne(INGREDIENT_SLOT);
        consumeOne(FUEL_SLOT);
        pending.clear();
        pending.putAll(entries);
        activeIngredientName = BrewingRecipes.ingredientName(ingredientMat, ingredientId);
        long now = System.currentTimeMillis();
        brewStart = now;
        brewEnd = now + BrewingRecipes.BREW_TIME_MS;
        brewing = true;
        startTicker();
        updateProgressIndicator();
    }

    private void startTicker() {
        cancelTicker();
        tickerTask = MinecraftServer.getSchedulerManager().submitTask(() -> {
            if (cleanedUp) return TaskSchedule.stop();
            if (player.getOpenInventory() != inventory) {
                cleanup();
                return TaskSchedule.stop();
            }
            if (!brewing) {
                tickerTask = null;
                return TaskSchedule.stop();
            }
            if (System.currentTimeMillis() >= brewEnd) {
                finishBrew();
                return TaskSchedule.stop();
            }
            updateProgressIndicator();
            return TaskSchedule.tick(2);
        }, ExecutionType.TICK_END);
    }

    private void finishBrew() {
        tickerTask = null;
        if (!brewing) return;
        brewing = false;
        int produced = 0;
        for (Map.Entry<Integer, BrewEntry> entry : pending.entrySet()) {
            int slot = entry.getKey();
            PotionState current = BrewingItems.getState(inventory.getItemStack(slot));
            if (current == null || !current.equals(entry.getValue().input())) continue;
            inventory.setItemStack(slot, BrewingItems.createStack(entry.getValue().output()));
            produced++;
        }
        pending.clear();
        if (produced > 0) {
            double xp = BrewingRecipes.ALCHEMY_XP_PER_POTION * produced;
            try {
                SkillRegistry.grantXp(player, SkillType.ALCHEMY, xp);
            } catch (Throwable ignored) {
            }
            player.sendMessage(text("<gray>Brewing complete! <green>+" + (int) xp + " Alchemy XP"));
            player.playSound(Sound.sound(Key.key("block.brewing_stand.brew"), Sound.Source.BLOCK, 1f, 1f));
        }
        updateIdle("Place potions, an ingredient and Blaze Powder.");
        MinecraftServer.getSchedulerManager().scheduleNextTick(this::refresh);
    }

    private void updateIdle(String hint) {
        List<String> lore = new ArrayList<>();
        lore.add(hint);
        lore.add("");
        lore.add("<gray>Potions: <white>3 slots <gray>above");
        lore.add("<gray>Fuel: <gold>Blaze Powder");
        lore.add("<gray>Ingredient: see <green>Brewing Guide");
        inventory.setItemStack(PROGRESS_SLOT, BrewingItems.icon(Material.CLOCK, "<yellow>Brewing Progress", lore));
    }

    private void updateProgressIndicator() {
        if (!brewing) return;
        long total = Math.max(1L, brewEnd - brewStart);
        long remaining = Math.max(0L, brewEnd - System.currentTimeMillis());
        double progress = Math.max(0.0, Math.min(1.0, 1.0 - (double) remaining / total));
        int bars = 20;
        int filled = (int) Math.round(progress * bars);
        String bar = "<green>" + "|".repeat(filled) + "<gray>" + "|".repeat(bars - filled);
        String time = String.format(Locale.ROOT, "%.1fs", remaining / 1000.0);
        inventory.setItemStack(PROGRESS_SLOT, BrewingItems.icon(Material.CLOCK, "<gold>Brewing...",
                "<gray>Progress: " + bar,
                "<gray>Time remaining: <yellow>" + time,
                "<gray>Ingredient: <white>" + activeIngredientName,
                "<gray>Brewing " + pending.size() + " potion(s)."));
    }

    private void consumeOne(int slot) {
        ItemStack stack = inventory.getItemStack(slot);
        if (stack.isAir()) return;
        if (stack.amount() <= 1) inventory.setItemStack(slot, ItemStack.AIR);
        else inventory.setItemStack(slot, stack.withAmount(stack.amount() - 1));
    }

    private void cancelTicker() {
        if (tickerTask != null) {
            try {
                tickerTask.cancel();
            } catch (Throwable ignored) {
            }
            tickerTask = null;
        }
    }

    private void cleanup() {
        if (cleanedUp) return;
        cleanedUp = true;
        cancelTicker();
        brewing = false;
        pending.clear();
        for (int slot : POTION_SLOTS) returnSlot(slot);
        returnSlot(FUEL_SLOT);
        returnSlot(INGREDIENT_SLOT);
    }

    private void returnSlot(int slot) {
        ItemStack stack = inventory.getItemStack(slot);
        if (stack == null || stack.isAir()) return;
        inventory.setItemStack(slot, ItemStack.AIR);
        BrewingManager.giveOrDrop(player, stack);
    }

    /** Layout sanity check used by self-test. */
    public static List<String> layoutProblems() {
        List<String> problems = new ArrayList<>();
        List<Integer> all = new ArrayList<>();
        for (int s : POTION_SLOTS) all.add(s);
        all.add(FUEL_SLOT);
        all.add(INGREDIENT_SLOT);
        all.add(PROGRESS_SLOT);
        all.add(LABEL_SLOT);
        all.add(GUIDE_SLOT);
        all.add(WATER_SLOT);
        all.add(CLOSE_SLOT);
        all.add(KIT_SLOT);
        all.add(AWKWARD_SLOT);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int s : all) {
            if (s < 0 || s >= INVENTORY_SIZE) problems.add("slot out of bounds: " + s);
            if (!seen.add(s)) problems.add("duplicate slot: " + s);
        }
        if (POTION_SLOTS.length != 3) problems.add("expected 3 potion slots");
        return problems;
    }
}
