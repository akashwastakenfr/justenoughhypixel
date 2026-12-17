package fun.ascent.skyblock.slayer;

import fun.ascent.skyblock.entity.loot.DropTable;
import fun.ascent.skyblock.entity.mob.MobCategory;
import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.entity.mob.ai.LastAttackerTarget;
import fun.ascent.skyblock.entity.mob.ai.MeleeChaseGoal;
import fun.ascent.skyblock.entity.mob.ai.NearestPlayerTarget;
import fun.ascent.skyblock.player.stats.Stats;
import lombok.NonNull;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.entity.ai.TargetSelector;
import net.minestom.server.instance.Instance;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Short-lived Slayer boss add (Primordial Hatchling / Alpha Pup). */
public final class SlayerMinion extends SkyblockMobEntity {

    private final String name;
    private final int level;
    private final float health;
    private final float damage;
    private final float speed;
    private final MobCategory category;
    private long spawnedAt;

    private SlayerMinion(EntityType type, String name, int level, float health, float damage, float speed, MobCategory category) {
        super(type, true);
        this.name = name;
        this.level = level;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.category = category;
        finishSetup();
    }

    public static SlayerMinion spawnSpiderling(Instance instance, Pos pos, int tier) {
        EntityType type = tier >= 5 ? EntityType.CAVE_SPIDER : EntityType.SPIDER;
        String name = tier >= 5 ? "Primordial Minion" : "Primordial Hatchling";
        SlayerMinion minion = new SlayerMinion(type, name, 50 + tier * 12,
                200f * tier, 25f * tier, 85f, MobCategory.ARTHROPOD);
        if (instance != null && pos != null) minion.setInstance(instance, pos);
        return minion;
    }

    public static SlayerMinion spawnAlphaPup(Instance instance, Pos pos, int tier) {
        SlayerMinion minion = new SlayerMinion(EntityType.WOLF, "Alpha Pup", 30 + tier * 15,
                500f * tier, 40f * tier, 100f, MobCategory.ANIMAL);
        if (instance != null && pos != null) minion.setInstance(instance, pos);
        return minion;
    }

    @Override
    public void onSpawn() {
        spawnedAt = System.currentTimeMillis();
    }

    @Override
    public void tick(long time) {
        if (spawnedAt > 0 && System.currentTimeMillis() - spawnedAt > 25_000L) {
            remove();
            return;
        }
        super.tick(time);
    }

    @Override
    public String displayName() { return name; }

    @Override
    public int level() { return level; }

    @Override
    public float baseStat(Stats stat) {
        return switch (stat) {
            case HEALTH -> health;
            case DAMAGE -> damage;
            case SPEED -> speed;
            default -> 0f;
        };
    }

    @Override
    public @NonNull List<MobCategory> categories() {
        return List.of(category);
    }

    @Override
    public @NotNull List<GoalSelector> buildGoals() {
        return List.of(new MeleeChaseGoal(this, 2.0, 20));
    }

    @Override
    public @NotNull List<TargetSelector> buildTargets() {
        return List.of(new LastAttackerTarget(this, 20), new NearestPlayerTarget(this, 16));
    }

    @Override
    public long attackCooldown() { return 1000L; }

    @Override
    public double combatXpReward() { return 0.0; }

    @Override
    public double coinsReward() { return 0.0; }

    @Override
    public int xpOrbReward() { return 0; }

    @Override
    public @Nullable DropTable dropTable() { return null; }
}
