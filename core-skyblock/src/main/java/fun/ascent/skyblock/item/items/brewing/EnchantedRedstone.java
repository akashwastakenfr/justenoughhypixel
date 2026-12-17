package fun.ascent.skyblock.item.items.brewing;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

/** Universal Alchemy catalyst: extends potions (Redstone equivalent). */
public class EnchantedRedstone implements ItemDefinition {

    @Override
    public String getItemId() {
        return "ENCHANTED_REDSTONE";
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("Enchanted Redstone")
                .description(
                        "<gray>Alchemy catalyst.",
                        "",
                        "<gray>Use in place of <red>Redstone <gray>at a",
                        "<gray>Brewing Stand to extend potions",
                        "<gray>to <green>8:00<gray>.")
                .consumable(false)
                .reforgeable(false);
    }
}
