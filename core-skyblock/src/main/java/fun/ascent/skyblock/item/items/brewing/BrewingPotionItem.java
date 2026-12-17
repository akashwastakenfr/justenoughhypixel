package fun.ascent.skyblock.item.items.brewing;

import fun.ascent.skyblock.brewing.BrewingItems;
import fun.ascent.skyblock.brewing.BrewingManager;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;

import java.util.List;

/**
 * Generic item definition backing every brewed potion stack
 * (CustomData id = BREWING_POTION, descriptor in CustomData "brewing").
 */
public class BrewingPotionItem implements ItemDefinition {

    public static final String ITEM_ID = BrewingItems.ITEM_ID;

    private static final ItemAbility ABILITY = new ItemAbility(
            "Drink Potion", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Drink this potion."), 0, 0, 0, 0
    );

    @Override
    public String getItemId() {
        return ITEM_ID;
    }

    @Override
    public ItemAbility ability() {
        return ABILITY;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("Brewed Potion")
                .description("<gray>Brewed at a Brewing Stand.", "<yellow>Right-click to drink!")
                .consumable(true)
                .reforgeable(false)
                .unstackable(true);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        BrewingManager.drinkHeld(player);
    }
}
