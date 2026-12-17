package fun.ascent.skyblock.item.items.brewing;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

/** Universal item modifier: apply to weapons/armor in an Anvil. */
public class BookOfStats implements ItemDefinition {

    @Override
    public String getItemId() {
        return "BOOK_OF_STATS";
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("Book of Stats")
                .description(
                        "<gray>Universal item modifier.",
                        "",
                        "<gray>Apply to a weapon or armor piece in an",
                        "<gray>Anvil to track its kills.",
                        "",
                        "<gray>Can only be applied once per item.")
                .consumable(false)
                .reforgeable(false)
                .unstackable(true);
    }
}
