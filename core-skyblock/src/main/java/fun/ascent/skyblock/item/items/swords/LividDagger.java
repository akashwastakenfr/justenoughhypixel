package fun.ascent.skyblock.item.items.swords;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.combat.CombatCalculator;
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
 * Livid Dagger (Catacombs Floor V legendary sword).
 *
 * <p>Stats come from the Hypixel item data cache: +210 Damage, +60 Strength,
 * +100% Crit Chance, +50 Attack Speed, +50% Crit Damage. Passive: critical
 * hits deal +100% damage when attacking from behind.</p>
 */
public class LividDagger implements ItemDefinition {

    public static final String ID = "LIVID_DAGGER";

    private static final ItemAbility ABILITY = new ItemAbility(
            "Throw", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Throw your dagger at your enemies!"),
            150, 0, 0, 5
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
                .ability(ABILITY)
                .description("Your Critical Hits deal <red>100% <gray>more damage",
                        "if you are behind your target.");
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        Instance instance = player.getInstance();
        if (instance == null) return;

        Pos eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vec dir = player.getPosition().direction();
        SkyblockMobEntity target = findTarget(instance, eye, dir, 24.0, 1.35);

        player.playSound(Sound.sound(Key.key("item.trident.throw"), Sound.Source.PLAYER, 1.0f, 1.25f));

        if (target == null) {
            player.sendActionBar(text("<gray>Throw <red>missed!"));
            return;
        }

        double damage = CombatCalculator.playerHitsMob(player, target, player.getItemInMainHand(), true).damage();
        target.damage(new Damage(DamageType.PLAYER_ATTACK, player, player, player.getPosition(), (float) damage));
        player.playSound(Sound.sound(Key.key("entity.arrow.hit_player"), Sound.Source.PLAYER, 0.8f, 1.6f));
        player.sendActionBar(text("<red>Throw <gray>hit " + target.displayName() + "<gray>!"));
    }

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
            Vec perpendicular = to.sub(look.mul(along));
            if (perpendicular.length() > radius) continue;
            if (along < bestDist) {
                bestDist = along;
                best = mob;
            }
        }
        return best;
    }
}
