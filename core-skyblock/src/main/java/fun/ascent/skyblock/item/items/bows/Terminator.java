package fun.ascent.skyblock.item.items.bows;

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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static fun.ascent.common.StringUtility.text;

/**
 * Terminator (Enderman Slayer VII legendary shortbow, API id {@code TERMINATOR}).
 *
 * <p>Stats come from the Hypixel item data cache: +310 Damage, +50 Strength,
 * +250% Crit Damage, +40% Attack Speed. Shortbow fires 3 arrows instantly per
 * shot (0.5s cooldown), can damage endermen and divides the player's Crit
 * Chance by 4.</p>
 *
 * <p>Salvation: after landing 3 hits, Left Click fires a 32 block penetrating
 * beam that hits up to 5 enemies and always crits (1 Soulflow, 0.25s cooldown).
 * Because the server currently only routes right-click item use to
 * {@link ItemDefinition}, the ability is also available on sneak + right-click
 * and {@link #onLeftClick(SkyblockPlayer)} is implemented for left-click
 * wiring.</p>
 */
public class Terminator implements ItemDefinition {

    public static final String ID = "TERMINATOR";

    private static final int SALVATION_HITS_REQUIRED = 3;
    private static final int SALVATION_MAX_TARGETS = 5;
    private static final double ARROW_RANGE = 32.0;
    private static final long SHOT_COOLDOWN_MS = 500L;
    private static final long SALVATION_COOLDOWN_MS = 250L;

    private static final ItemAbility SALVATION = new ItemAbility(
            "Salvation", ItemAbility.AbilityType.LEFT_CLICK,
            List.of("Can be casted after landing <gold>3 <gray>hits.",
                    "Shoot a beam, penetrating up to <yellow>5 <gray>enemies.",
                    "The beam always crits.",
                    "<dark_gray>Cooldown: <green>0.25s"),
            0, 1, 0, 0
    );

    // Runtime-only abilities. They are not added to builder lore: Salvation is
    // the displayed Left Click ability while normal right-click fires arrows.
    private static final ItemAbility SHOOT_RUNTIME = new ItemAbility(
            "Shortbow", ItemAbility.AbilityType.RIGHT_CLICK, List.of(), 0, 0, 0, 0);
    private static final ItemAbility SALVATION_RUNTIME = new ItemAbility(
            "Salvation", ItemAbility.AbilityType.SNEAK, List.of(), 0, 0, 0, 0);

    private static final Map<UUID, Integer> SALVATION_HITS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_SHOT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_SALVATION = new ConcurrentHashMap<>();

    @Override
    public String getItemId() {
        return ID;
    }

    @Override
    public ItemAbility ability() {
        return SALVATION;
    }

    @Override
    public ItemAbility ability(boolean sneaking) {
        return sneaking ? SALVATION_RUNTIME : SHOOT_RUNTIME;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .description("<gray>Shoots <aqua>3 <gray>arrows at once.",
                        "<gray>Can damage endermen.",
                        " ",
                        "<red>Divides your <blue>☣ Crit Chance <red>by 4!",
                        "<dark_gray>Shot Cooldown: <green>0.5s")
                .ability(SALVATION);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        if (player.isSneaking()) {
            castSalvation(player);
        } else {
            shoot(player);
        }
    }

    @Override
    public void onLeftClick(SkyblockPlayer player) {
        castSalvation(player);
    }

    private void shoot(SkyblockPlayer player) {
        Instance instance = player.getInstance();
        if (instance == null) return;
        if (SALVATION_HITS.size() > 512) SALVATION_HITS.clear();

        UUID uuid = player.getUuid();
        long now = System.currentTimeMillis();
        Long previous = LAST_SHOT.put(uuid, now);
        if (previous != null && now - previous < SHOT_COOLDOWN_MS) return;

        Pos origin = player.getPosition();
        Pos eye = origin.add(0, player.getEyeHeight(), 0);
        double critChance = Math.max(0.0, Math.min(100.0, player.playerStat(Stats.CRITICAL_CHANCE))) / 4.0;

        int hits = 0;
        for (int yawOffset : new int[]{0, -5, 5}) {
            Vec dir = origin.withYaw(origin.yaw() + yawOffset).direction().normalize();
            SkyblockMobEntity target = findTarget(instance, eye, dir, ARROW_RANGE, 0.9);
            if (target == null) continue;

            boolean crit = Math.random() * 100.0 < critChance;
            double damage = arrowDamage(player, target, crit);
            target.damage(new Damage(DamageType.ARROW, player, player, player.getPosition(), (float) damage));
            hits++;
        }

        player.playSound(Sound.sound(Key.key("entity.arrow.shoot"), Sound.Source.PLAYER, 0.9f, 1.5f));
        if (hits > 0) {
            addSalvationHits(player, hits);
        }
    }

    private void castSalvation(SkyblockPlayer player) {
        UUID uuid = player.getUuid();
        int hits = SALVATION_HITS.getOrDefault(uuid, 0);
        if (hits < SALVATION_HITS_REQUIRED) {
            player.sendActionBar(text("<red>Salvation is not ready! <gray>Land <yellow>"
                    + (SALVATION_HITS_REQUIRED - hits) + " <gray>more hits."));
            return;
        }

        long now = System.currentTimeMillis();
        Long previous = LAST_SALVATION.get(uuid);
        if (previous != null && now - previous < SALVATION_COOLDOWN_MS) return;

        Instance instance = player.getInstance();
        if (instance == null) return;

        Pos origin = player.getPosition();
        Pos eye = origin.add(0, player.getEyeHeight(), 0);
        Vec dir = origin.direction().normalize();

        List<SkyblockMobEntity> targets = new ArrayList<>();
        for (Entity entity : instance.getNearbyEntities(eye, ARROW_RANGE)) {
            if (!(entity instanceof SkyblockMobEntity mob) || mob.isRemoved() || mob.isDead()) continue;
            Pos mobPos = mob.getPosition();
            Vec to = new Vec(mobPos.x() - eye.x(), mobPos.y() + 0.9 - eye.y(), mobPos.z() - eye.z());
            double along = to.dot(dir);
            if (along <= 0 || along > ARROW_RANGE) continue;
            if (to.sub(dir.mul(along)).length() > 1.5) continue;
            targets.add(mob);
        }
        targets.sort(Comparator.comparingDouble(m -> m.getPosition().distanceSquared(eye)));

        SALVATION_HITS.put(uuid, 0);
        LAST_SALVATION.put(uuid, now);

        int struck = 0;
        for (SkyblockMobEntity mob : targets) {
            if (struck >= SALVATION_MAX_TARGETS) break;
            double damage = arrowDamage(player, mob, true);
            mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), (float) damage));
            struck++;
        }

        player.playSound(Sound.sound(Key.key("entity.wither.shoot"), Sound.Source.PLAYER, 1.0f, 1.6f));
        if (struck > 0) {
            player.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.5f, 1.6f));
            player.sendActionBar(text("<red>Salvation <gray>penetrated <yellow>" + struck + " <gray>enemies!"));
        } else {
            player.sendActionBar(text("<red>Salvation <gray>missed!"));
        }
    }

    private void addSalvationHits(SkyblockPlayer player, int amount) {
        int total = SALVATION_HITS.merge(player.getUuid(), amount,
                (oldValue, added) -> Math.min(SALVATION_HITS_REQUIRED, oldValue + added));
        if (total >= SALVATION_HITS_REQUIRED) {
            player.sendActionBar(text("<green>T3!"));
        } else if (total == 2) {
            player.sendActionBar(text("<gold>T2"));
        } else if (total == 1) {
            player.sendActionBar(text("<red>T1"));
        }
    }

    private static double arrowDamage(SkyblockPlayer player, SkyblockMobEntity mob, boolean crit) {
        double weaponDamage = Math.max(0.0, player.playerStat(Stats.DAMAGE));
        double strength = player.playerStat(Stats.STRENGTH);
        double critDamage = player.playerStat(Stats.CRITICAL_DAMAGE);
        double defense = mob.baseStat(Stats.DEFENSE);
        return CombatCalculator.computeMeleeDamage(weaponDamage, strength, critDamage, crit, defense, 0.0);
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
