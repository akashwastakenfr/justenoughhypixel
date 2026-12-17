package fun.ascent.skyblock.item.items;

import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.player.SkyblockPlayer;

public interface ItemDefinition {

    String getItemId();

    SkyblockItem.Builder apply(SkyblockItem.Builder builder);

    default ItemAbility ability() { return null; }

    /**
     * Ability used for a right-click while the player is sneaking. Multi-ability
     * items such as Aspect of the Void override this (Instant Transmission vs
     * Ether Transmission); regular items keep using {@link #ability()}.
     */
    default ItemAbility ability(boolean sneaking) { return ability(); }

    default void onRightClick(SkyblockPlayer player) {}

    default void onLeftClick(SkyblockPlayer player) {}
}
