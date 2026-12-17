package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;

import java.util.List;

import static fun.ascent.common.StringUtility.text;

public class GiantsSword implements ItemDefinition {

    private static final ItemAbility ABILITY = new ItemAbility(
            "Giant's Slam", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Slam your sword into the ground dealing <red>100,000",
                    "<gray>damage to nearby enemies."),
            100, 0, 0, 30
    );

    @Override
    public String getItemId() {
        return "GIANTS_SWORD";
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

        // Giant sword drop: heavy falling anvil slam (NOT the explosion used by Hyperion).
        player.playSound(Sound.sound(Key.key("block.anvil.land"), Sound.Source.PLAYER, 1.0f, 0.75f));
        player.playSound(Sound.sound(Key.key("block.anvil.place"), Sound.Source.PLAYER, 0.7f, 0.6f));

        int hit = 0;
        for (Entity entity : player.getInstance().getNearbyEntities(player.getPosition(), 7.0)) {
            if (!(entity instanceof SkyblockMobEntity mob) || mob.isRemoved()) continue;
            double dx = mob.getPosition().x() - player.getPosition().x();
            double dz = mob.getPosition().z() - player.getPosition().z();
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 0.001) {
                mob.setVelocity(new Vec(dx / len * 1.6, 0.8, dz / len * 1.6));
            }
            float abilityHit = (float) fun.ascent.skyblock.player.combat.CombatCalculator.abilityDamage(player, 100000.0);
            mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), abilityHit));
            hit++;
        }
        player.sendActionBar(text(hit > 0
                ? "<red>Giant's Slam <gray>hit <yellow>" + hit + " <gray>enemies!"
                : "<gray>Giant's Slam <red>missed!"));
    }
}
