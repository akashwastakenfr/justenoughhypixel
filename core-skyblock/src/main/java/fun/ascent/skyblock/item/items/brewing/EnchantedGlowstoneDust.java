package fun.ascent.skyblock.item.items.brewing;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

/** Universal Alchemy catalyst: upgrades potions to tier II (Glowstone Dust equivalent). */
public class EnchantedGlowstoneDust implements ItemDefinition {

    @Override
    public String getItemId() {
        return "ENCHANTED_GLOWSTONE_DUST";
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("Enchanted Glowstone Dust")
                .description(
                        "<gray>Alchemy catalyst.",
                        "",
                        "<gray>Use in place of <yellow>Glowstone Dust <gray>at a",
                        "<gray>Brewing Stand to upgrade potions to",
                        "<light_purple>level II<gray>.")
                .consumable(false)
                .reforgeable(false);
    }
}
