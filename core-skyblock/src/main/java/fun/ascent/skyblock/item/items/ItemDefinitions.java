package fun.ascent.skyblock.item.items;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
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
        try {
            for (ItemDefinition def : ItemCatalog.all()) {
                if (def.getItemId() == null) continue;
                ItemDefinition previous = DEFINITIONS.put(def.getItemId(), def);
                if (previous != null) {
                    LOGGER.warn("Duplicate item definition for {}: {} replaced by {}",
                            def.getItemId(), previous.getClass().getSimpleName(), def.getClass().getSimpleName());
                }
            }
        } catch (Throwable t) {
            LOGGER.error("Failed to initialise item definitions", t);
        }
        LOGGER.info("Registered {} item definitions.", DEFINITIONS.size());
    }

    public static ItemDefinition get(String itemId) {
        return DEFINITIONS.get(itemId);
    }

    public static boolean has(String itemId) {
        return DEFINITIONS.containsKey(itemId);
    }
}
