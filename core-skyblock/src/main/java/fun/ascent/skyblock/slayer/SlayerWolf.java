package fun.ascent.skyblock.slayer;

import fun.ascent.skyblock.entity.loot.DropTable;
import fun.ascent.skyblock.entity.loot.MobDrop;
import fun.ascent.skyblock.entity.mob.MobCategory;
import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.entity.mob.ai.LastAttackerTarget;
import fun.ascent.skyblock.entity.mob.ai.MeleeChaseGoal;
import fun.ascent.skyblock.entity.mob.ai.NearestPlayerTarget;
import fun.ascent.skyblock.player.stats.Stats;
import lombok.NonNull;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.entity.ai.TargetSelector;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Ruins quest mob: [Lv11] Wolf (500 HP, 75 DMG, +16 Combat XP). */
public final class SlayerWolf extends SkyblockMobEntity {

    public SlayerWolf() {
        super(EntityType.WOLF);
    }

    @Override
    public String displayName() { return "Wolf"; }

    @Override
    public int level() { return 11; }

    @Override
    public float baseStat(Stats stat) {
        return switch (stat) {
            case HEALTH -> 500f;
            case DAMAGE -> 75f;
            case SPEED -> 95f;
            default -> 0f;
        };
    }

    @Override
    public @NonNull List<MobCategory> categories() {
        return List.of(MobCategory.ANIMAL);
    }

    @Override
    public @NotNull List<GoalSelector> buildGoals() {
        return List.of(new MeleeChaseGoal(this, 1.8, 20));
    }

    @Override
    public @NotNull List<TargetSelector> buildTargets() {
        return List.of(new LastAttackerTarget(this, 14), new NearestPlayerTarget(this, 12));
    }

    @Override
    public long attackCooldown() { return 800L; }

    @Override
    public double combatXpReward() { return 16.0; }

    @Override
    public double coinsReward() { return 3.0; }

    @Override
    public int xpOrbReward() { return 12; }

    @Override
    public @Nullable DropTable dropTable() {
        return new DropTable() {
            @Override
            public List<MobDrop> drops() {
                return List.of(new MobDrop(ItemStack.of(Material.BONE), 100.0, 1, 1));
            }
        };
    }
}
