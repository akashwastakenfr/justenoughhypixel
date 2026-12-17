package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;

import java.util.List;

public class AspectOfTheDragon implements ItemDefinition {

    private static final ItemAbility ABILITY = new ItemAbility(
            "Dragon Rage", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("All Monsters in front of you take <red>12,000 <gray>damage.",
                    "Hit monsters take large knockback."),
            100, 0, 0, 0
    );

    @Override
    public String getItemId() {
        return "ASPECT_OF_THE_DRAGON";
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
        if (player.getInstance() == null) return;
        player.playSound(net.kyori.adventure.sound.Sound.sound(
                net.kyori.adventure.key.Key.key("entity.ender_dragon.growl"),
                net.kyori.adventure.sound.Sound.Source.PLAYER, 1f, 0.8f));
        player.playSound(net.kyori.adventure.sound.Sound.sound(
                net.kyori.adventure.key.Key.key("entity.generic.explode"),
                net.kyori.adventure.sound.Sound.Source.PLAYER, 1f, 1f));
        for (Entity entity : player.getInstance().getNearbyEntities(player.getPosition(), 6)) {
            if (!(entity instanceof SkyblockMobEntity mob) || mob.isRemoved()) continue;
            double dx = mob.getPosition().x() - player.getPosition().x();
            double dz = mob.getPosition().z() - player.getPosition().z();
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 0.001) {
                mob.setVelocity(new Vec(dx / len * 1.4, 0.7, dz / len * 1.4));
            }
            float abilityHit = (float) fun.ascent.skyblock.player.combat.CombatCalculator.abilityDamage(player, 12000.0);
            mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), abilityHit));
        }
    }
}
