package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.util.ItemTeleport;

import java.util.List;

public class AspectOfTheVoid implements ItemDefinition {

    private static final ItemAbility ABILITY = new ItemAbility(
            "Instant Transmission", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Teleport <green>12 blocks</green> ahead of you."),
            45, 0, 0, 0
    );

    private static final ItemAbility ETHER_ABILITY = new ItemAbility(
            "Ether Transmission", ItemAbility.AbilityType.SNEAK,
            List.of("Teleport to your targeted block up to <green>57 blocks</green> away."),
            0, 0, 0, 0
    );

    @Override
    public String getItemId() {
        return "ASPECT_OF_THE_VOID";
    }

    @Override
    public ItemAbility ability() {
        return ABILITY;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder.ability(ABILITY).ability(ETHER_ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        if (player.isSneaking()) {
            ItemTeleport.teleport(player, 57, true);
            return;
        }
        ItemTeleport.teleport(player, 12, false);
    }
}
