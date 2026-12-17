package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.combat.CombatCalculator;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.instance.Instance;

/**
 * Small shared helpers for the dungeon weapon ability implementations
 * (aimed target lookup and magic-damage explosion).
 */
final class DungeonWeaponSupport {

    private DungeonWeaponSupport() {}

    /** Finds the first living Skyblock mob near the player's crosshair ray. */
    static SkyblockMobEntity findTarget(Instance instance, Pos eye, Vec dir, double range, double radius) {
        SkyblockMobEntity best = null;
        double bestDist = Double.MAX_VALUE;
        Vec look = dir.normalize();
        for (Entity entity : instance.getNearbyEntities(eye, range)) {
            if (!(entity instanceof SkyblockMobEntity mob) || mob.isRemoved() || mob.isDead()) continue;
            Pos mobPos = mob.getPosition();
            Vec to = new Vec(mobPos.x() - eye.x(), mobPos.y() + 0.9 - eye.y(), mobPos.z() - eye.z());
            double along = to.dot(look);
            if (along <= 0 || along > range) continue;
            if (to.sub(look.mul(along)).length() > radius) continue;
            if (along < bestDist) {
                bestDist = along;
                best = mob;
            }
        }
        return best;
    }

    /** Deals magic ability damage based on {@code baseAbilityDamage} to all mobs within radius. */
    static int damageNearby(Instance instance, SkyblockPlayer player, Pos center, double radius, double baseAbilityDamage) {
        double abilityHit = CombatCalculator.abilityDamage(player, baseAbilityDamage);
        int hit = 0;
        for (Entity entity : instance.getNearbyEntities(center, radius)) {
            if (!(entity instanceof SkyblockMobEntity mob) || mob.isRemoved() || mob.isDead()) continue;
            mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), (float) abilityHit));
            hit++;
        }
        return hit;
    }

    /** Simple melee-scaled hit used by projectile-style abilities. */
    static double meleeHit(SkyblockPlayer player, SkyblockMobEntity mob) {
        return CombatCalculator.playerHitsMob(player, mob, player.getItemInMainHand(), false).damage();
    }
}
