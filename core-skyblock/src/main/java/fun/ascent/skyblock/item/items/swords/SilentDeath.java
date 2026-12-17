package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.instance.Instance;

import java.util.List;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

/**
 * Silent Death (Catacombs Floor V miniboss drop from Shadow Assassins).
 *
 * <p>The API exposes this item as floor-scaled tiers, so the base stats are
 * applied here: +85 Damage, +31 Strength, +9% Crit Damage, +1% Crit Chance.
 * Shadowstep teleports behind the aimed enemy up to 20 blocks away, grants
 * +25 Strength for 10 seconds and has a 60 second cooldown.</p>
 */
public class SilentDeath implements ItemDefinition {

    public static final String ID = "SILENT_DEATH";

    private static final ItemAbility ABILITY = new ItemAbility(
            "Shadowstep", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Teleport behind the targeted enemy up to <green>20 <gray>blocks",
                    "away and gain <red>+25 Strength <gray>for <green>10 <gray>seconds.",
                    "Killing an enemy resets the cooldown."),
            0, 0, 0, 60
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
                .stat(Stats.DAMAGE, 85)
                .stat(Stats.STRENGTH, 31)
                .stat(Stats.CRITICAL_DAMAGE, 9)
                .stat(Stats.CRITICAL_CHANCE, 1)
                .ability(ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        Instance instance = player.getInstance();
        if (instance == null) return;

        Pos eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vec dir = player.getPosition().direction().normalize();
        SkyblockMobEntity target = findTarget(instance, eye, dir, 20.0, 1.5);
        if (target == null) {
            player.sendActionBar(text("<red>Shadowstep <gray>found no target!"));
            return;
        }

        Pos mobPos = target.getPosition();
        Vec behind = mobPos.direction().mul(-1.25);
        Pos destination = mobPos.add(behind.x(), 0.0, behind.z()).withLookAt(mobPos.add(0, 1.0, 0));
        player.teleport(destination);
        player.setVelocity(Vec.ZERO);
        player.applyEffect("shadowstep_strength", Map.of(Stats.STRENGTH, 25.0), 10);
        player.playSound(Sound.sound(Key.key("entity.enderman.teleport"), Sound.Source.PLAYER, 1.0f, 1.1f));
        player.sendActionBar(text("<red>Shadowstep <gray>behind " + target.displayName() + "<gray>!"));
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
