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
 * Spirit Sceptre (Hypixel item id {@code BAT_WAND}).
 *
 * <p>Stats come from the Hypixel item data cache: +180 Damage, +300
 * Intelligence. Guided Bat shoots a spirit bat that explodes for 2,000 base
 * damage (0.2 Intelligence scaling) in a 6 block radius for 200 Mana.</p>
 */
public class SpiritSceptre implements ItemDefinition {

    public static final String ID = "BAT_WAND";

    private static final double EXPLOSION_RADIUS = 6.0;

    private static final ItemAbility ABILITY = new ItemAbility(
            "Guided Bat", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Shoots a guided spirit bat, following your aim and",
                    "exploding for <red>2,000 <gray>damage.",
                    "<dark_gray>Intelligence Scaling: <red>0.2"),
            200, 0, 0, 0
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
        return builder.ability(ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        Instance instance = player.getInstance();
        if (instance == null) return;

        Pos eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vec dir = player.getPosition().direction().normalize();
        SkyblockMobEntity target = findTarget(instance, eye, dir, 32.0, 1.6);
        Pos explosion = target != null ? target.getPosition().add(0, 0.8, 0) : eye.add(dir.mul(12.0));

        player.playSound(Sound.sound(Key.key("entity.bat.ambient"), Sound.Source.PLAYER, 1.2f, 0.8f));
        player.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.9f, 1.25f));

        double base = 2000.0 + 0.2 * Math.max(0.0, player.playerStat(Stats.INTELLIGENCE));
        double damage = CombatCalculator.abilityDamage(player, base);

        int hit = 0;
        for (Entity entity : instance.getNearbyEntities(explosion, EXPLOSION_RADIUS)) {
            if (!(entity instanceof SkyblockMobEntity mob) || mob.isRemoved() || mob.isDead()) continue;
            mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), (float) damage));
            hit++;
        }
        player.sendActionBar(text(hit > 0
                ? "<red>Guided Bat <gray>exploded on <yellow>" + hit + " <gray>enemies!"
                : "<gray>Guided Bat <red>exploded in mid-air!"));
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
