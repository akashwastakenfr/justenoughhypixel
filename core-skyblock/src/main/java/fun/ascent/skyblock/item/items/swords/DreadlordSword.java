package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.combat.CombatCalculator;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.instance.Instance;

import java.util.List;

import static fun.ascent.common.StringUtility.text;

/**
 * Dreadlord Sword (Catacombs rare drop from Crypt Dreadlords).
 *
 * <p>The Hypixel API exposes this item's stats as floor-scaled tiers only, so
 * the base Floor I stats are applied here: +52 Damage, +23 Strength, +85
 * Intelligence. Dreadlord shoots a skull that explodes for 500 base damage
 * (0.3 Intelligence scaling) in a 3 block radius for 40 Mana.</p>
 */
public class DreadlordSword implements ItemDefinition {

    public static final String ID = "CRYPT_DREADLORD_SWORD";

    private static final ItemAbility ABILITY = new ItemAbility(
            "Dreadlord", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Shoot a skull that deals <red>500 <gray>damage.",
                    "<dark_gray>Intelligence Scaling: <red>0.3"),
            40, 0, 0, 0
    );

    @Override
    public String getItemId() {
        return ID;
    }

    @Override
    public ItemAbility ability() {
        return ABILITY;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .stat(Stats.DAMAGE, 52)
                .stat(Stats.STRENGTH, 23)
                .stat(Stats.INTELLIGENCE, 85)
                .ability(ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        Instance instance = player.getInstance();
        if (instance == null) return;

        Pos eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vec dir = player.getPosition().direction().normalize();
        SkyblockMobEntity target = findTarget(instance, eye, dir, 28.0, 1.5);
        Pos explosion = target != null ? target.getPosition().add(0, 0.8, 0) : eye.add(dir.mul(10.0));

        player.playSound(Sound.sound(Key.key("entity.wither.shoot"), Sound.Source.PLAYER, 0.8f, 1.3f));
        player.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.6f, 1.5f));

        double base = 500.0 + 0.3 * Math.max(0.0, player.playerStat(Stats.INTELLIGENCE));
        double damage = CombatCalculator.abilityDamage(player, base);
        int hit = 0;
        for (Entity entity : instance.getNearbyEntities(explosion, 3.0)) {
            if (!(entity instanceof SkyblockMobEntity mob) || mob.isRemoved() || mob.isDead()) continue;
            mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), (float) damage));
            hit++;
        }
        player.sendActionBar(text(hit > 0
                ? "<red>Dreadlord <gray>hit <yellow>" + hit + " <gray>enemies!"
                : "<gray>Dreadlord <red>missed!"));
    }

    private static SkyblockMobEntity findTarget(Instance instance, Pos eye, Vec dir, double range, double radius) {
        SkyblockMobEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity entity : instance.getNearbyEntities(eye, range)) {
            if (!(entity instanceof SkyblockMobEntity mob) || mob.isRemoved() || mob.isDead()) continue;
            Pos mobPos = mob.getPosition();
            Vec to = new Vec(mobPos.x() - eye.x(), mobPos.y() + 0.9 - eye.y(), mobPos.z() - eye.z());
            double along = to.dot(dir);
            if (along <= 0 || along > range) continue;
            if (to.sub(dir.mul(along)).length() > radius) continue;
            if (along < bestDist) {
                bestDist = along;
                best = mob;
            }
        }
        return best;
    }
}
