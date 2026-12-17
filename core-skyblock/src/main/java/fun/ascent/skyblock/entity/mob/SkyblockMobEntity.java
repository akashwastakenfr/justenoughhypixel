package fun.ascent.skyblock.entity.mob;

import fun.ascent.common.StringUtility;
import fun.ascent.skyblock.entity.display.DroppedItemEntity;
import fun.ascent.skyblock.entity.display.FloatingTextEntity;
import fun.ascent.skyblock.entity.loot.DropTable;
import fun.ascent.skyblock.entity.loot.MobDrop;
import fun.ascent.skyblock.entity.mob.impl.SkinOverride;
import fun.ascent.skyblock.enchantment.EnchantmentNBT;
import fun.ascent.skyblock.enchantment.EnchantmentRegistry;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.combat.CombatListener;
import fun.ascent.skyblock.player.skill.SkillRegistry;
import fun.ascent.skyblock.player.skill.SkillType;
import fun.ascent.skyblock.player.stats.Stats;
import lombok.Getter;
import lombok.NonNull;
import lombok.Setter;
import net.kyori.adventure.text.Component;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.*;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.entity.ai.TargetSelector;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.item.ItemStack;
import net.minestom.server.entity.metadata.avatar.MannequinMeta;
import net.minestom.server.entity.metadata.display.TextDisplayMeta;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.player.ResolvableProfile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import static fun.ascent.skyblock.player.stats.Stats.*;
import static net.minestom.server.entity.attribute.Attribute.*;

@Getter
public abstract class SkyblockMobEntity extends EntityCreature {

    @Getter
    private static final List<SkyblockMobEntity> activeMobs = new CopyOnWriteArrayList<>();

    private FloatingTextEntity nameplate;
    private Component currentNameplate;
    private final AtomicLong lastAttackMillis = new AtomicLong(0);
    @Setter
    private String zoneId;

    protected SkyblockMobEntity(EntityType type) {
        this(type, false);
    }

    /**
     * Deferred-init constructor for configurable mobs. Subclasses pass true and
     * call {@link #finishSetup()} after their own fields are initialised.
     */
    protected SkyblockMobEntity(EntityType type, boolean deferSetup) {
        super(type);
        if (!deferSetup) {
            finishSetup();
        }
    }

    protected final void finishSetup() {
        setupBaseAttributes();
        addAIGroup(buildGoals(), buildTargets());

        if (this instanceof SkinOverride skin) {
            applySkin(skin);
        }

        currentNameplate = buildNameplateComponent(baseStat(HEALTH), baseStat(HEALTH));
        nameplate = new FloatingTextEntity(currentNameplate, meta -> meta.setTranslation(new Vec(0, nameplateOffset(), 0)));

        onSetup();
    }

    private void setupBaseAttributes() {
        getAttribute(MAX_HEALTH).setBaseValue(baseStat(HEALTH));
        getAttribute(MOVEMENT_SPEED).setBaseValue((baseStat(SPEED) / 1000f) * 2.5f);
        setHealth(baseStat(HEALTH));
    }

    private void applySkin(SkinOverride skin) {
        if (skin.skinTexture() == null || skin.skinSignature() == null) return;
        editEntityMeta(MannequinMeta.class, meta -> {
            PlayerSkin ps = new PlayerSkin(skin.skinTexture(), skin.skinSignature());
            meta.setProfile(new ResolvableProfile(ps));
        });
    }

    @Override
    public void spawn() {
        super.spawn();
        activeMobs.add(this);
        nameplate.setInstance(getInstance(), getPosition());
        addPassenger(nameplate);
        syncNameplate();
        onSpawn();
    }

    @Override
    public void updateNewViewer(@NotNull Player player) {
        super.updateNewViewer(player);
        if (nameplate != null) {
            nameplate.updateNewViewer(player);
        }
    }

    @Override
    public boolean damage(@NotNull Damage source) {
        boolean applied = super.damage(source);
        if (!applied) return false;

        if (source.getSource() != null) {
            takeKnockback(
                    0.4f,
                    Math.sin(source.getSource().getPosition().yaw() * Math.PI / 180),
                    -Math.cos(source.getSource().getPosition().yaw() * Math.PI / 180)
            );
        }

        currentNameplate = buildNameplateComponent(getHealth(), baseStat(HEALTH));
        if (nameplate != null) {
            nameplate.editEntityMeta(TextDisplayMeta.class, meta -> meta.setText(currentNameplate));
        }

        return true;
    }

    @Override
    public void kill() {
        if (nameplate != null) {
            removePassenger(nameplate);
            nameplate.remove();
            nameplate = null;
        }

        CombatListener.cleanMobData(getUuid());

        activeMobs.remove(this);
        super.kill();

        if (getLastDamageSource() != null && getLastDamageSource().getAttacker() instanceof SkyblockPlayer killer) {
            onKilledBy();

            ItemStack killerHand = killer.getEquipment(EquipmentSlot.MAIN_HAND);
            int experienceLevel = EnchantmentNBT.getEnchantmentLevel(killerHand, EnchantmentRegistry.EXPERIENCE);

            double combatXp = combatXpReward() * (1.0 + experienceLevel * 0.125)
                    * fun.ascent.skyblock.enchantment.EnchantmentEffects.combatXpMultiplier(killer);
            if (combatXp > 0) {
                SkillRegistry.grantXp(killer, SkillType.COMBAT, combatXp);
            }

            double coins = coinsReward();
            if (coins > 0) {
                killer.addCoins(coins);
            }

            int xpOrbs = xpOrbReward();
            if (xpOrbs > 0 && getInstance() != null) {
                ExperienceOrb orb = new ExperienceOrb((short) xpOrbs);
                orb.setInstance(getInstance(), getPosition().add(0, 0.5, 0));
            }

            int lootingLevel = EnchantmentNBT.getEnchantmentLevel(killerHand, EnchantmentRegistry.LOOTING);
            boolean telekinesis = EnchantmentNBT.getEnchantmentLevel(killerHand, EnchantmentRegistry.TELEKINESIS) > 0;
            DropTable table = dropTable();
            if (table != null && getInstance() != null) {
                Pos dropPos = getPosition().add(0, 0.5, 0);
                for (MobDrop drop : table.roll(killer)) {
                    int amount = drop.rolledAmount();
                    if (lootingLevel > 0) {
                        double bonus = lootingLevel * 0.15;
                        int extra = (int) bonus;
                        if (Math.random() < bonus - extra) extra++;
                        amount += extra;
                    }
                    ItemStack stack = drop.item().withAmount(amount);
                    if (ItemNBT.getItemId(stack) == null) {
                        stack = ItemRegistry.createSkyblockOrVanillaStack(stack.material(), stack.amount());
                    }
                    if (telekinesis) {
                        boolean added = killer.getInventory().addItemStack(stack);
                        if (added) continue;
                    }
                    DroppedItemEntity dropped = new DroppedItemEntity(stack, killer);
                    dropped.setInstance(getInstance(), dropPos);
                }
            }
        }
    }

    @Override
    public void remove() {
        if (nameplate != null) {
            removePassenger(nameplate);
            nameplate.remove();
            nameplate = null;
        }
        CombatListener.cleanMobData(getUuid());
        activeMobs.remove(this);
        super.remove();
    }

    @Override
    public void tick(long time) {
        Instance world = getInstance();
        if (world == null) return;

        Pos pos = getPosition();
        if (!world.isChunkLoaded(pos)) {
            world.loadChunk(pos).join();
        }

        pushOverlappingMobs();

        try {
            super.tick(time);
        } catch (Exception ignored) {
        }

        syncNameplate();
    }

    private void syncNameplate() {
        if (nameplate == null || nameplate.isRemoved()) return;

        Instance world = getInstance();
        if (world == null) return;

        if (nameplate.getInstance() != world) {
            nameplate.setInstance(world, getPosition());
        }

        if (!getPassengers().contains(nameplate)) {
            addPassenger(nameplate);
        }
    }

    private void pushOverlappingMobs() {
        for (SkyblockMobEntity other : activeMobs) {
            if (other == this) continue;
            if (other.getInstance() != getInstance()) continue;

            double dx = getPosition().x() - other.getPosition().x();
            double dz = getPosition().z() - other.getPosition().z();
            double distSq = dx * dx + dz * dz;

            if (distSq < 0.0001) continue;

            double combined = (getBoundingBox().width() + other.getBoundingBox().width()) / 2.0 * 1.5;
            if (distSq >= combined * combined) continue;

            double dist = Math.sqrt(distSq);
            double overlap = combined - dist;
            double nx = dx / dist;
            double nz = dz / dist;

            double base = overlap * 1.2;
            double motionMult = 1.0 + Math.max(getVelocity().length(), other.getVelocity().length()) * 2.0;
            double push = Math.min(base * motionMult, 0.8);

            setVelocity(getVelocity().add(nx * push, 0, nz * push));
            other.setVelocity(other.getVelocity().add(-nx * push, 0, -nz * push));
        }
    }

    private Component buildNameplateComponent(float hp, float max) {
        MobCategory primary = categories().getFirst();
        return StringUtility.text(
                "<dark_gray>[<gray>Lv" + level() + "<dark_gray>] "
                        + primary.prefix() + " <red>"
                        + displayName()
                        + " <green>" + Math.round(hp)
                        + "<white>/<green>" + Math.round(max)
        );
    }

    public boolean tryAttack() {
        long now = System.currentTimeMillis();
        return lastAttackMillis.getAndUpdate(last ->
                now - last >= attackCooldown() ? now : last
            ) + attackCooldown() <= now;
    }

    public double combatXpReward() {
        return 0.0;
    }

    public double coinsReward() {
        return 0.0;
    }

    public int xpOrbReward() {
        return 0;
    }

    public float nameplateOffset() {
        return 0.3f;
    }

    public void onSetup() {}

    public void onSpawn() {}

    public void onKilledBy() {}

    public abstract String displayName();

    public abstract int level();

    public abstract float baseStat(Stats stat);

    public abstract @NonNull List<MobCategory> categories();

    public abstract @NotNull List<GoalSelector> buildGoals();

    public abstract @NotNull List<TargetSelector> buildTargets();

    public abstract long attackCooldown();

    public abstract @Nullable DropTable dropTable();

}
