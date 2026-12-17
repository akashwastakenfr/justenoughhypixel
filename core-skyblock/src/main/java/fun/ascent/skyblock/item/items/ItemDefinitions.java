package fun.ascent.skyblock.item.items;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry of custom item behaviour definitions.
 *
 * <p>Uses the explicit {@link ItemCatalog} manifest instead of scanning the
 * classpath with Reflections. This is faster on the fat runtime jar and makes
 * adding/removing item behaviours a one-line change.</p>
 */
public class ItemDefinitions {
    private static final Logger LOGGER = LoggerFactory.getLogger(ItemDefinitions.class);
    private static final Map<String, ItemDefinition> DEFINITIONS = new HashMap<>();

    public static void init() {
        DEFINITIONS.clear();
        List<ItemDefinition> catalog;
        try {
            catalog = ItemCatalog.all();
        } catch (Throwable t) {
            LOGGER.error("Failed to build item catalog", t);
            catalog = List.of();
        }
        for (ItemDefinition def : catalog) {
            try {
                if (def == null || def.getItemId() == null) continue;
                String id = def.getItemId().toUpperCase(java.util.Locale.ROOT);
                ItemDefinition previous = DEFINITIONS.put(id, def);
                if (previous != null) {
                    LOGGER.warn("Duplicate item definition for {}: {} replaced by {}",
                            def.getItemId(), previous.getClass().getSimpleName(), def.getClass().getSimpleName());
                }
            } catch (Throwable t) {
                LOGGER.error("Failed to register item definition {}", def, t);
            }
        }
        LOGGER.info("Registered {} item definitions.", DEFINITIONS.size());
    }

    public static ItemDefinition get(String itemId) {
        if (itemId == null) return null;
        ItemDefinition def = DEFINITIONS.get(itemId);
        return def != null ? def : DEFINITIONS.get(itemId.toUpperCase(java.util.Locale.ROOT));
    }

    public static boolean has(String itemId) {
        return get(itemId) != null;
    }

    public static java.util.Collection<ItemDefinition> getAll() {
        return DEFINITIONS.values();
    }
}
