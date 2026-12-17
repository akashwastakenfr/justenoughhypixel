package fun.ascent.skyblock.brewing;

import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.items.ItemDefinitions;
import fun.ascent.skyblock.item.items.brewing.BrewingPotionItem;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.PlayerHand;
import net.minestom.server.event.player.PlayerBlockInteractEvent;
import net.minestom.server.event.player.PlayerUseItemEvent;
import net.minestom.server.instance.block.Block;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import static fun.ascent.common.StringUtility.text;

/**
 * Entry point for the Alchemy / Brewing system.
 *
 * Wiring (Main.initCore, after EventManager.initialise()):
 *   BrewingManager.init();
 * CommandCatalog:  commands.add(new BrewingCommand());
 * ItemCatalog:     items.add(new BrewingPotionItem()); // plus optional universal item defs
 *
 * init() is idempotent and is also called lazily by /brewing and BrewingMenu.open.
 */
public final class BrewingManager {

    private static volatile boolean initialized;

    private BrewingManager() {}

    /** Registers the Brewing Stand block listener and the potion-use fallback listener. */
    public static synchronized void init() {
        if (initialized) return;
        initialized = true;
        try {
            var handler = MinecraftServer.getGlobalEventHandler();
            handler.addListener(PlayerBlockInteractEvent.class, BrewingManager::onBlockInteract);
            handler.addListener(PlayerUseItemEvent.class, BrewingManager::onUseItemFallback);
        } catch (Throwable ignored) {
            // Server not started yet: lazy calls will retry.
            initialized = false;
        }
    }

    public static void ensureInit() {
        if (!initialized) init();
    }

    public static void openMenu(SkyblockPlayer player) {
        ensureInit();
        BrewingMenu.open(player);
    }

    public static void openPotionBag(SkyblockPlayer player) {
        ensureInit();
        PotionBagMenu.open(player);
    }

    private static void onBlockInteract(PlayerBlockInteractEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
        Block block = event.getBlock();
        if (block == null || !Block.BREWING_STAND.name().equals(block.name())) return;
        event.setCancelled(true);
        event.setBlockingItemUse(true);
        BrewingMenu.open(player);
    }

    /**
     * Fallback for servers where BrewingPotionItem has not been added to ItemCatalog yet.
     * When the definition IS registered, the core PlayerItemUseEvent dispatches to
     * BrewingPotionItem.onRightClick -> drinkHeld, so this listener stays out of the way.
     */
    private static void onUseItemFallback(PlayerUseItemEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
        if (event.getHand() != PlayerHand.MAIN) return;
        ItemStack stack = event.getItemStack();
        if (!BrewingItems.isBrewingPotion(stack)) return;
        String id = ItemNBT.getItemId(stack);
        if (ItemDefinitions.get(id) instanceof BrewingPotionItem) return;
        if (BrewingItems.getState(player.getItemInMainHand()) == null) return;
        event.setCancelled(true);
        player.clearItemUse();
        drinkHeld(player);
    }

    /** Drinks the custom potion in the player's main hand (safe no-op for non-potion items). */
    public static void drinkHeld(SkyblockPlayer player) {
        if (player == null) return;
        ItemStack held = player.getItemInMainHand();
        PotionState state = BrewingItems.getState(held);
        if (state == null) return;
        if (!state.kind().isEffect()) {
            player.sendMessage(text("<red>This potion is not drinkable! Brew it first."));
            return;
        }
        if (player.isGodPotionActive() && BrewingEffects.isCoveredByGodPotion(state.kind())) {
            player.sendMessage(text("<red>You already have a God Potion active!"));
            player.sendMessage(text("<gray>Your potion would have no effect."));
            return;
        }
        player.setItemInHand(PlayerHand.MAIN, held.withAmount(a -> a - 1));
        BrewingEffects.apply(player, state);
        String duration = state.kind().isInstant() ? "" : " <gray>(<green>" + state.durationText() + "<gray>)";
        player.sendMessage(text("<gray>You drank " + state.nameColor() + state.displayName() + "<gray>!" + duration));
        player.playSound(Sound.sound(Key.key("entity.generic.drink"), Sound.Source.PLAYER, 1f, 1f));
    }

    public static void giveWaterBottles(SkyblockPlayer player) {
        for (int i = 0; i < 3; i++) giveOrDrop(player, BrewingItems.createStack(PotionState.water()));
        playPickup(player);
    }

    public static void giveAwkwardPotions(SkyblockPlayer player) {
        for (int i = 0; i < 3; i++) giveOrDrop(player, BrewingItems.createStack(PotionState.awkward()));
        playPickup(player);
    }

    /** Complete test kit: water bottles, every ingredient, fuel and modifiers. */
    public static void giveBrewingKit(SkyblockPlayer player) {
        if (player == null) return;
        giveWaterBottles(player);
        giveVanilla(player, Material.NETHER_WART, 8);
        giveVanilla(player, Material.BLAZE_POWDER, 16);
        giveVanilla(player, Material.SUGAR, 4);
        giveVanilla(player, Material.SPIDER_EYE, 4);
        giveVanilla(player, Material.FEATHER, 4);
        giveVanilla(player, Material.GHAST_TEAR, 4);
        giveVanilla(player, Material.GLISTERING_MELON_SLICE, 4);
        giveVanilla(player, Material.LAPIS_LAZULI, 4);
        giveVanilla(player, Material.TURTLE_HELMET, 4);
        giveVanilla(player, Material.MAGMA_CREAM, 4);
        giveVanilla(player, Material.GOLDEN_CARROT, 4);
        giveVanilla(player, Material.PUFFERFISH, 4);
        giveVanilla(player, Material.RABBIT_FOOT, 4);
        giveVanilla(player, Material.REDSTONE, 8);
        giveVanilla(player, Material.GLOWSTONE_DUST, 8);
        giveVanilla(player, Material.GUNPOWDER, 4);
        giveOrDrop(player, BrewingItems.createUniversalStack("enchanted_redstone"));
        giveOrDrop(player, BrewingItems.createUniversalStack("enchanted_glowstone_dust"));
        player.sendMessage(text("<green>Brewing kit added to your inventory (or dropped if full)."));
    }

    private static void giveVanilla(SkyblockPlayer player, Material material, int amount) {
        giveOrDrop(player, ItemStack.of(material, amount));
    }

    private static void playPickup(SkyblockPlayer player) {
        try {
            player.playSound(Sound.sound(Key.key("entity.item.pickup"), Sound.Source.PLAYER, 0.8f, 1.2f));
        } catch (Throwable ignored) {
        }
    }

    public static void sendRecipeGuide(SkyblockPlayer player) {
        if (player == null) return;
        for (String line : BrewingRecipes.recipeLines()) player.sendMessage(text(line));
    }

    /** Give helper: drops at the player's feet when the inventory is full; never voids items. */
    public static void giveOrDrop(SkyblockPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isAir()) return;
        try {
            if (player.getInventory().addItemStack(stack)) return;
        } catch (Throwable ignored) {
        }
        try {
            if (player.dropItem(stack)) return;
        } catch (Throwable ignored) {
        }
        try {
            player.sendMessage(text("<red>Inventory full - could not give " + stack.material().name() + "."));
        } catch (Throwable ignored) {
        }
    }
}
