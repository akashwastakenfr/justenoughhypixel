package fun.ascent.skyblock.item.items.accessories;

import fun.ascent.skyblock.accessories.Accessory;
import fun.ascent.skyblock.accessories.AccessoryRegistry;
import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.stats.Stats;

import java.util.Locale;
import java.util.Map;

/**
 * Shared {@link ItemDefinition} implementation for accessories.
 * Metadata (display name, stats, lore, rarity) lives in {@link AccessoryRegistry}.
 */
public abstract class AccessoryItem implements ItemDefinition {

    private final String itemId;

    protected AccessoryItem(String itemId) {
        this.itemId = itemId.toUpperCase(Locale.ROOT);
    }

    @Override
    public String getItemId() {
        return itemId;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        Accessory accessory = AccessoryRegistry.get(itemId);
        if (accessory == null) return builder;
        builder.displayName(accessory.displayName())
                .itemType(ItemType.ACCESSORY)
                .npcSellPrice(accessory.npcSellPrice())
                .enchantable(false)
                .reforgeable(false)
                .unstackable(true);
        for (Map.Entry<Stats, Double> entry : accessory.stats().entrySet()) {
            builder.stat(entry.getKey(), entry.getValue());
        }
        if (!accessory.lore().isEmpty()) {
            builder.description(accessory.lore().toArray(new String[0]));
        }
        return builder;
    }
}
