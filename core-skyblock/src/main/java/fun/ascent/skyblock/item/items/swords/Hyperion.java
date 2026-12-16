package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.util.ItemTeleport;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;

import java.util.List;

public class Hyperion implements ItemDefinition {

    private static final ItemAbility ABILITY = new ItemAbility(
            "Wither Impact", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Teleport <green>10 blocks</green> ahead of you. Then implode dealing",
                    "<red>10,000 <gray>damage to nearby enemies. Also applies the Wither",
                    "Shield scroll ability reducing mob damage taken and granting",
                    "an absorption shield for <green>5 <gray>seconds."),
            25, 0, 0, 0
    );

    @Override
    public String getItemId() {
        return "HYPERION";
    }

    @Override
    public ItemAbility ability() {
        return ABILITY;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .ability(ABILITY)
                .description("Deals +<red>50% <gray>damage to",
                        "Withers. Grants <red>+1 Damage",
                        "and <green>+2 Intelligence",
                        "per <red>Catacombs <gray>level.");
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        player.playSound(net.kyori.adventure.sound.Sound.sound(
                net.kyori.adventure.key.Key.key("entity.wither.spawn"),
                net.kyori.adventure.sound.Sound.Source.PLAYER, 1f, 1f));
        ItemTeleport.teleport(player, 10, false);
        if (player.getInstance() == null) return;
        player.playSound(net.kyori.adventure.sound.Sound.sound(
                net.kyori.adventure.key.Key.key("entity.generic.explode"),
                net.kyori.adventure.sound.Sound.Source.PLAYER, 1f, 1f));
        for (Entity entity : player.getInstance().getNearbyEntities(player.getPosition(), 6)) {
            if (entity instanceof SkyblockMobEntity mob && !mob.isRemoved()) {
                mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), 10000f));
            }
        }
    }
}
