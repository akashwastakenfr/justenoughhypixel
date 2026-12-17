package fun.ascent.skyblock.item.items.brewing;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

/** Universal item modifier: extends Hot Potato Books from 10 to 15 in an Anvil. */
public class FumingPotatoBook implements ItemDefinition {

    @Override
    public String getItemId() {
        return "FUMING_POTATO_BOOK";
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("Fuming Potato Book")
                .description(
                        "<gray>Universal item modifier.",
                        "",
                        "<gray>Apply to armor or weapons that already",
                        "<gray>have <green>10 Hot Potato Books <gray>in an Anvil.",
                        "<gray>Up to <green>5 <gray>can be applied per item.")
                .consumable(false)
                .reforgeable(false)
                .unstackable(true);
    }
}
