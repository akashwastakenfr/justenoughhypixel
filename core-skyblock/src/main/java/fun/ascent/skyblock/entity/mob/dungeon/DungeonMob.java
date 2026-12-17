package fun.ascent.skyblock.entity.mob.dungeon;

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
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.entity.ai.TargetSelector;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Configurable Catacombs mob / boss. Stats are scaled per floor by the
 * dungeon spawner; a single class keeps entity behaviour consistent.
 */
public class DungeonMob extends SkyblockMobEntity {

    private final String mobName;
    private final int mobLevel;
    private final float health;
    private final float damage;
    private final float speed;
    private final double combatXp;
    private final double coins;
    private final int orbXp;
    private final MobCategory category;
    private final boolean boss;
    private final Runnable onKill;
    private boolean killCallbackFired;
    private boolean shielded;

    public DungeonMob(EntityType type, String name, int level, double health, double damage, double speed,
                      double combatXp, double coins, int orbXp, MobCategory category,
                      boolean boss, @Nullable Runnable onKill) {
        super(type, true);
        this.mobName = name;
        this.mobLevel = level;
        this.health = (float) health;
        this.damage = (float) damage;
        this.speed = (float) speed;
        this.combatXp = combatXp;
        this.coins = coins;
        this.orbXp = orbXp;
        this.category = category;
        this.boss = boss;
        this.onKill = onKill;
        finishSetup();
        applyEquipment(type, boss);
    }

    private void applyEquipment(EntityType type, boolean boss) {
        if (type == EntityType.ZOMBIE || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.HUSK) {
            setEquipment(EquipmentSlot.HELMET, ItemStack.of(boss ? Material.NETHERITE_HELMET : Material.IRON_HELMET));
            setEquipment(EquipmentSlot.CHESTPLATE, ItemStack.of(boss ? Material.NETHERITE_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE));
            setEquipment(EquipmentSlot.LEGGINGS, ItemStack.of(boss ? Material.NETHERITE_LEGGINGS : Material.CHAINMAIL_LEGGINGS));
            setEquipment(EquipmentSlot.BOOTS, ItemStack.of(boss ? Material.NETHERITE_BOOTS : Material.CHAINMAIL_BOOTS));
            setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(boss ? Material.NETHERITE_SWORD : Material.IRON_SWORD));
        } else if (type == EntityType.SKELETON || type == EntityType.STRAY) {
            setEquipment(EquipmentSlot.HELMET, ItemStack.of(Material.CHAINMAIL_HELMET));
            setEquipment(EquipmentSlot.CHESTPLATE, ItemStack.of(Material.CHAINMAIL_CHESTPLATE));
            setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(Material.BOW));
        } else if (type == EntityType.WITHER_SKELETON) {
            setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(boss ? Material.NETHERITE_SWORD : Material.STONE_SWORD));
        } else if (type == EntityType.DROWNED) {
            setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(Material.TRIDENT));
        }
    }

    public void setShielded(boolean shielded) {
        this.shielded = shielded;
    }

    public boolean isShielded() {
        return shielded;
    }

    @Override
    public boolean damage(@NotNull net.minestom.server.entity.damage.Damage source) {
        if (shielded) return false;
        return super.damage(source);
    }

    @Override
    public void kill() {
        boolean wasAlive = !isDead() && !isRemoved();
        super.kill();
        if (wasAlive && !killCallbackFired) {
            killCallbackFired = true;
            if (onKill != null) {
                try {
                    onKill.run();
                } catch (Exception e) {
                    System.err.println("[Dungeon] Mob kill callback failed: " + e.getMessage());
                }
            }
        }
    }

    @Override
    public String displayName() {
        return mobName;
    }

    @Override
    public int level() {
        return mobLevel;
    }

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
        return List.of(new MeleeChaseGoal(this, 2.4, 20));
    }

    @Override
    public @NotNull List<TargetSelector> buildTargets() {
        return List.of(
                new LastAttackerTarget(this, 40),
                new NearestPlayerTarget(this, boss ? 24 : 14)
        );
    }

    @Override
    public long attackCooldown() {
        return boss ? 700L : 500L;
    }

    @Override
    public double combatXpReward() {
        return combatXp;
    }

    @Override
    public double coinsReward() {
        return coins;
    }

    @Override
    public int xpOrbReward() {
        return orbXp;
    }

    @Override
    public @Nullable DropTable dropTable() {
        return new DropTable() {
            @Override
            public List<MobDrop> drops() {
                if (boss) {
                    return List.of(
                            new MobDrop(ItemStack.of(Material.ROTTEN_FLESH), 100.0, 3, 6),
                            new MobDrop(ItemStack.of(Material.BONE), 100.0, 3, 5),
                            new MobDrop(ItemStack.of(Material.GOLD_INGOT), 50.0, 2, 4),
                            new MobDrop(ItemStack.of(Material.DIAMOND), 25.0, 1, 2)
                    );
                }
                return List.of(
                        new MobDrop(ItemStack.of(Material.ROTTEN_FLESH), 60.0, 1, 2),
                        new MobDrop(ItemStack.of(Material.BONE), 35.0, 1, 1),
                        new MobDrop(ItemStack.of(Material.GOLD_NUGGET), 8.0, 1, 2)
                );
            }
        };
    }
}
