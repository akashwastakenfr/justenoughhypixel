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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static fun.ascent.common.StringUtility.text;

/**
 * Shadow Fury (Catacombs Floor V legendary sword).
 *
 * <p>Stats come from the Hypixel item data cache: +300 Damage, +130 Strength,
 * +30 Speed, +30% Crit Damage. Ability teleports behind up to 5 enemies
 * within 12 blocks, roots them briefly and strikes each one.</p>
 */
public class ShadowFury implements ItemDefinition {

    public static final String ID = "SHADOW_FURY";

    private static final ItemAbility ABILITY = new ItemAbility(
            "Shadow Fury", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Rapidly teleports you to up to <aqua>5 <gray>enemies within",
                    "<yellow>12 <gray>blocks, rooting each of them and allowing",
                    "you to hit them."),
            0, 0, 0, 15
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
        // Hypixel API exposes this stat as WALK_SPEED, which the item cache
        // parser does not map to Stats.SPEED; apply the +30 Speed here.
        return builder
                .stat(Stats.SPEED, 30)
                .ability(ABILITY);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        Instance instance = player.getInstance();
        if (instance == null) return;

        List<SkyblockMobEntity> targets = new ArrayList<>();
        for (Entity entity : instance.getNearbyEntities(player.getPosition(), 12.0)) {
            if (entity instanceof SkyblockMobEntity mob && !mob.isRemoved() && !mob.isDead()) {
                targets.add(mob);
            }
        }
        targets.sort(Comparator.comparingDouble(m -> m.getPosition().distanceSquared(player.getPosition())));
        if (targets.size() > 5) targets = targets.subList(0, 5);

        if (targets.isEmpty()) {
            player.sendActionBar(text("<gray>Shadow Fury <red>found no targets!"));
            return;
        }

        for (SkyblockMobEntity mob : targets) {
            Pos mobPos = mob.getPosition();
            Vec behind = mobPos.direction().mul(-1.25);
            Pos destination = mobPos.add(behind.x(), 0.0, behind.z()).withLookAt(mobPos.add(0, 1.0, 0));
            player.teleport(destination);
            mob.setVelocity(Vec.ZERO);
            double damage = CombatCalculator.playerHitsMob(player, mob, player.getItemInMainHand(), true).damage();
            mob.damage(new Damage(DamageType.PLAYER_ATTACK, player, player, player.getPosition(), (float) damage));
            player.playSound(Sound.sound(Key.key("entity.enderman.teleport"), Sound.Source.PLAYER, 0.7f, 1.4f));
        }
        player.sendActionBar(text("<red>Shadow Fury <gray>struck <yellow>" + targets.size() + " <gray>enemies!"));
    }
}
