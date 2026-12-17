package fun.ascent.skyblock.events;

import fun.ascent.skyblock.events.impl.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Explicit list of all core gameplay event listeners. Replaces classpath
 * scanning with a fast, easy-to-read manifest.
 */
public final class EventCatalog {

    private EventCatalog() {}

    public static List<SEvent<?>> all() {
        List<SEvent<?>> events = new ArrayList<>();

        // Player lifecycle
        events.add(new PlayerJoinPreEvent());
        events.add(new PlayerJoinPostEvent());
        events.add(new PlayerDisconnectCleanupEvent());
        events.add(new MovePlayerEvent());

        // Blocks & crafting
        events.add(new PlayerBreakBlockEvent());
        events.add(new PlayerPlaceBlockEvent());
        events.add(new PlayerInventoryCraftEvent());
        events.add(new CollectionAddEvent());
        events.add(new CraftingTableInteractEvent());
        events.add(new EnchantingTableInteractEvent());

        // Items
        events.add(new PlayerItemUseEvent());
        events.add(new PlayerItemClickEvent());
        events.add(new PlayerItemPickupEvent());
        events.add(new PlayerDropItemEvent());
        events.add(new RodInteractionHandler());

        // Social / menus
        events.add(new PlayerInteractPlayerEvent());
        events.add(new TradeClickEvent());
        events.add(new TradeCloseEvent());

        return events;
    }
}
