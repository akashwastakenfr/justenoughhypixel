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

/** Spider's Den quest mob: [Lv2] Splitter Spider (60 HP, 10 DMG, +9 Combat XP). */
public final class SlayerSpider extends SkyblockMobEntity {

    public SlayerSpider() {
        super(EntityType.SPIDER);
    }

    @Override
    public String displayName() { return "Splitter Spider"; }

    @Override
    public int level() { return 2; }

    @Override
    public float baseStat(Stats stat) {
        return switch (stat) {
            case HEALTH -> 60f;
            case DAMAGE -> 10f;
            case SPEED -> 80f;
            default -> 0f;
        };
    }

    @Override
    public @NonNull List<MobCategory> categories() {
        return List.of(MobCategory.ARTHROPOD);
    }

    @Override
    public @NotNull List<GoalSelector> buildGoals() {
        return List.of(new MeleeChaseGoal(this, 1.8, 20));
    }

    @Override
    public @NotNull List<TargetSelector> buildTargets() {
        return List.of(new LastAttackerTarget(this, 12), new NearestPlayerTarget(this, 10));
    }

    @Override
    public long attackCooldown() { return 700L; }

    @Override
    public double combatXpReward() { return 9.0; }

    @Override
    public double coinsReward() { return 1.0; }

    @Override
    public int xpOrbReward() { return 1; }

    @Override
    public @Nullable DropTable dropTable() {
        return new DropTable() {
            @Override
            public List<MobDrop> drops() {
                return List.of(
                        new MobDrop(ItemStack.of(Material.STRING), 100.0, 1, 1),
                        new MobDrop(ItemStack.of(Material.SPIDER_EYE), 25.0, 1, 1)
                );
            }
        };
    }
}
