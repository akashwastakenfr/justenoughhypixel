package fun.ascent.skyblock.item.items.brewing;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

/** Universal item: Enchanted Redstone Lamp, usable as a Redstone catalyst in brewing. */
public class EnchantedRedstoneLamp implements ItemDefinition {

    @Override
    public String getItemId() {
        return "ENCHANTED_REDSTONE_LAMP";
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("Enchanted Redstone Lamp")
                .description(
                        "<gray>A lamp powered by enchanted redstone.",
                        "",
                        "<gray>Can be used as a <red>Redstone <gray>catalyst",
                        "<gray>in a Brewing Stand to extend potions.")
                .consumable(false)
                .reforgeable(false);
    }
}
