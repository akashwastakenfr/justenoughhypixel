package fun.ascent.skyblock.item.items.brewing;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

/** Universal item: compressed Enchanted Glowstone, usable as a Glowstone catalyst. */
public class EnchantedGlowstone implements ItemDefinition {

    @Override
    public String getItemId() {
        return "ENCHANTED_GLOWSTONE";
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("Enchanted Glowstone")
                .description(
                        "<gray>Compressed glowstone.",
                        "",
                        "<gray>Can be used as a <yellow>Glowstone Dust <gray>catalyst",
                        "<gray>in a Brewing Stand to upgrade potions.")
                .consumable(false)
                .reforgeable(false);
    }
}
