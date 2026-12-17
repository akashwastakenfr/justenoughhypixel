package fun.ascent.skyblock.item.items.brewing;

import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;

/** Universal item modifier: apply to armor in an Anvil. */
public class TheArtOfPeace implements ItemDefinition {

    @Override
    public String getItemId() {
        return "THE_ART_OF_PEACE";
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("The Art of Peace")
                .description(
                        "<gray>Universal item modifier.",
                        "",
                        "<gray>Apply to armor in an Anvil to gain",
                        "<gray>bonus stats based on its rarity.",
                        "",
                        "<gray>Can only be applied once per item.")
                .consumable(false)
                .reforgeable(false)
                .unstackable(true);
    }
}
