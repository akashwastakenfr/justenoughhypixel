package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;

import java.util.List;

import static fun.ascent.common.StringUtility.text;

public class AspectOfTheJerry implements ItemDefinition {

    private static final ItemAbility ABILITY = new ItemAbility(
            "Parley", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Channel your inner Jerry."),
            10, 0, 0, 0
    );

    @Override
    public String getItemId() {
        return "ASPECT_OF_THE_JERRY";
    }

    @Override
    public ItemAbility ability() {
        return ABILITY;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder.ability(ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        player.sendMessage(text("<green>Jerry!"));
        player.playSound(net.kyori.adventure.sound.Sound.sound(
                net.kyori.adventure.key.Key.key("entity.villager.ambient"),
                net.kyori.adventure.sound.Sound.Source.PLAYER, 1f, 1.3f));
    }
}
