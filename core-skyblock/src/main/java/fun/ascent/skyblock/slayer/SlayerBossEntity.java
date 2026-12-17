package fun.ascent.skyblock.slayer;

import fun.ascent.skyblock.entity.loot.DropTable;
import fun.ascent.skyblock.entity.mob.MobCategory;
import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.entity.mob.ai.LastAttackerTarget;
import fun.ascent.skyblock.entity.mob.ai.MeleeChaseGoal;
import fun.ascent.skyblock.entity.mob.ai.NearestPlayerTarget;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.combat.DamageIndicator;
import fun.ascent.skyblock.player.stats.Stats;
import lombok.NonNull;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.entity.ai.TargetSelector;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.instance.Instance;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hypixel Slayer boss entity. Handles per-tier health/damage, chase AI,
 * regen, timeout and simplified signature abilities while preserving the
 * official stat values and drop/XP rules (configured in {@link SlayerType}).
 */
public final class SlayerBossEntity extends SkyblockMobEntity {

    private final UUID ownerId;
    private final SlayerType slayerType;
    private final int tierNumber;
    private final SlayerTier tierData;
    private final int phase;
    private final String name;
    private final int bossLevel;
    private final float maxHealth;
    private final float attackDamage;
    private final float trueDamage;
    private final MobCategory category;

    private boolean resolved;
    private boolean rewardsSuppressed;
    private long spawnedAt;
    private long lastDamagedAt;
    private long nextRegenAt;
    private long nextSkillAt;
    private long nextPulseAt;
    private long enrageStartAt = -1L;
    private long enrageUntil = -1L;
    private boolean madAnnounced;
    private boolean enragedAnnounced;
    private double damageMultiplier = 1.0;
    private boolean web66Triggered;
    private boolean web33Triggered;
    private boolean pupsSpawned;
    private boolean phase66Triggered;
    private boolean phase33Triggered;
    private long howlUntil;
    private long nextHowlPulseAt;
    private long nextExplosionAt;
    private long nextThermonuclearAt;
    private final List<PendingExplosion> pendingExplosions = new ArrayList<>();

    private record PendingExplosion(Pos position, long dueAt, double radius, double damage, boolean trueDamage, boolean thermonuclear) {
    }

    public SlayerBossEntity(UUID ownerId, SlayerType slayerType, int tierNumber, int phase) {
        super(entityTypeFor(slayerType), true);
        this.ownerId = ownerId;
        this.slayerType = slayerType;
        this.tierNumber = Math.clamp(tierNumber, 1, SlayerType.MAX_TIER);
        this.tierData = slayerType.tier(this.tierNumber);
        this.phase = Math.max(1, phase);
        this.name = this.tierData.nameForPhase(this.phase);
        this.bossLevel = this.tierData.levelForPhase(this.phase);
        this.maxHealth = (float) this.tierData.healthForPhase(this.phase);
        this.attackDamage = (float) this.tierData.damageForPhase(this.phase);
        this.trueDamage = (float) this.tierData.trueDamageForPhase(this.phase);
        this.category = switch (slayerType) {
            case ZOMBIE -> MobCategory.UNDEAD;
            case SPIDER -> MobCategory.ARTHROPOD;
            case WOLF -> MobCategory.ANIMAL;
        };
        finishSetup();
        applyAppearance();
    }

    private static EntityType entityTypeFor(SlayerType type) {
        return switch (type) {
            case ZOMBIE -> EntityType.ZOMBIE;
            case SPIDER -> EntityType.SPIDER;
            case WOLF -> EntityType.WOLF;
        };
    }

    private void applyAppearance() {
        if (slayerType == SlayerType.ZOMBIE) {
            setEquipment(EquipmentSlot.HELMET, ItemStack.of(Material.NETHERITE_HELMET));
            setEquipment(EquipmentSlot.CHESTPLATE, ItemStack.of(Material.NETHERITE_CHESTPLATE));
            setEquipment(EquipmentSlot.LEGGINGS, ItemStack.of(Material.NETHERITE_LEGGINGS));
            setEquipment(EquipmentSlot.BOOTS, ItemStack.of(Material.NETHERITE_BOOTS));
            setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(tierNumber >= 5 ? Material.NETHERITE_HOE : Material.IRON_HOE));
        }
    }

    public UUID getOwnerId() { return ownerId; }
    public SlayerType getSlayerType() { return slayerType; }
    public int getTierNumber() { return tierNumber; }
    public SlayerTier getTierData() { return tierData; }
    public int getPhase() { return phase; }
    public double getMaxHealthValue() { return maxHealth; }
    public boolean isResolved() { return resolved; }
    public boolean isRewardsSuppressed() { return rewardsSuppressed; }

    public void markResolved() {
        resolved = true;
    }

    @Override
    public void onSpawn() {
        long now = System.currentTimeMillis();
        spawnedAt = now;
        lastDamagedAt = now;
        nextRegenAt = now + 5_000L;
        nextSkillAt = now + 4_000L;
        nextPulseAt = now + 1_000L;
        nextExplosionAt = now + 10_000L;
        nextThermonuclearAt = now + 30_000L;
    }

    @Override
    public boolean damage(@NotNull Damage source) {
        lastDamagedAt = System.currentTimeMillis();
        return super.damage(source);
    }

    @Override
    public void tick(long time) {
        super.tick(time);
        if (isDead() || isRemoved() || getInstance() == null || resolved) return;

        long now = System.currentTimeMillis();
        if (spawnedAt == 0L) onSpawn();

        long timeoutMs = slayerType == SlayerType.WOLF ? 240_000L : 180_000L;
        if (now - spawnedAt > timeoutMs) {
            SlayerManager.handleBossTimeout(this);
            return;
        }

        updateEnrage(now);
        processRegen(now);
        processPendingExplosions(now);
        processPassiveAura(now);
        processHowl(now);
        processLineSkills(now);
        processThresholds(now);
    }

    private void updateEnrage(long now) {
        if (slayerType != SlayerType.ZOMBIE || tierNumber < 3 || tierNumber > 4) return;
        if (enrageStartAt < 0L) enrageStartAt = spawnedAt + 40_000L;
        if (!madAnnounced && now >= enrageStartAt) {
            madAnnounced = true;
            broadcastNearby("<dark_red>Revenant Horror is getting mad!", 16);
        }
        if (!enragedAnnounced && now >= enrageStartAt + 5_000L) {
            enragedAnnounced = true;
            enrageUntil = now + 12_000L;
            damageMultiplier = 1.5;
            broadcastNearby("<red>Revenant Horror is ENRAGED!", 16);
        }
        if (enragedAnnounced && enrageUntil > 0L && now >= enrageUntil) {
            enrageUntil = -1L;
            damageMultiplier = 1.0;
            broadcastNearby("<gray>Revenant Horror calms down.", 16);
        }
    }

    private void processRegen(long now) {
        if (now < nextRegenAt) return;
        nextRegenAt = now + 2_000L;
        if (now - lastDamagedAt < 5_000L) return;
        double pct = slayerType == SlayerType.ZOMBIE && tierNumber >= 5 ? 0.002 : 0.01;
        double heal = Math.max(1.0, maxHealth * pct);
        if (getHealth() < maxHealth) {
            setHealth((float) Math.min(maxHealth, getHealth() + heal));
        }
    }

    private void processPendingExplosions(long now) {
        if (pendingExplosions.isEmpty()) return;
        Instance instance = getInstance();
        Iterator<PendingExplosion> it = pendingExplosions.iterator();
        while (it.hasNext()) {
            PendingExplosion explosion = it.next();
            if (now < explosion.dueAt()) continue;
            it.remove();
            if (instance == null) continue;
            if (explosion.thermonuclear()) {
                broadcastNearby("<red><bold>Boom!", 24);
                playSoundAt(instance, explosion.position(), "entity.generic.explode", 1.4f);
            } else {
                playSoundAt(instance, explosion.position(), "entity.generic.explode", 1.1f);
            }
            for (SkyblockPlayer target : nearbyPlayers(instance, explosion.position(), explosion.radius())) {
                damagePlayer(target, explosion.damage(), explosion.trueDamage());
            }
        }
    }

    private void processPassiveAura(long now) {
        if (slayerType != SlayerType.SPIDER || tierNumber < 2) return;
        if (now < nextPulseAt) return;
        nextPulseAt = now + 2_000L;
        Instance instance = getInstance();
        if (instance == null) return;
        int[] speedPct = {0, 10, 25, 50, 75};
        int[] vitalityPct = {0, 15, 30, 50, 75};
        int idx = Math.min(tierNumber, 5) - 1;
        Map<Stats, Double> debuff = Map.of(
                Stats.SPEED, -(double) speedPct[idx],
                Stats.VITALITY, -(double) vitalityPct[idx]
        );
        for (SkyblockPlayer target : nearbyPlayers(instance, getPosition(), 16.0)) {
            try {
                target.applyEffect("slayer_noxious", debuff, 3);
            } catch (RuntimeException ignored) {
            }
        }
    }

    private void processHowl(long now) {
        if (slayerType != SlayerType.WOLF || tierNumber < 3) return;
        if (howlUntil > 0L) {
            if (now <= howlUntil) {
                if (now >= nextHowlPulseAt) {
                    nextHowlPulseAt = now + 500L;
                    Instance instance = getInstance();
                    if (instance != null) {
                        double dmg = Math.max(1.0, trueDamage);
                        for (SkyblockPlayer target : nearbyPlayers(instance, getPosition(), 6.0)) {
                            damagePlayer(target, dmg, true);
                        }
                        playSoundAt(instance, getPosition(), "entity.wolf.howl", 1.2f);
                    }
                }
            } else {
                howlUntil = 0L;
            }
            return;
        }
        if (now >= nextSkillAt + 4_000L) {
            // staggered below in processLineSkills
        }
    }

    private void processLineSkills(long now) {
        switch (slayerType) {
            case ZOMBIE -> processZombieSkills(now);
            case SPIDER -> processSpiderSkills(now);
            case WOLF -> processWolfSkills(now);
        }
    }

    private void processZombieSkills(long now) {
        if (now < nextSkillAt) return;
        nextSkillAt = now + 4_000L;
        Instance instance = getInstance();
        if (instance == null) return;

        // Life Drain: drains health from nearby players and heals the boss.
        List<SkyblockPlayer> targets = nearbyPlayers(instance, getPosition(), 6.0);
        if (!targets.isEmpty()) {
            SkyblockPlayer target = targets.getFirst();
            double drain = Math.max(1.0, attackDamage * 0.5);
            double before = target.getCurrentHealth();
            damagePlayer(target, drain, false);
            double dealt = Math.max(0.0, before - target.getCurrentHealth());
            if (dealt > 0 && getHealth() < maxHealth) {
                setHealth((float) Math.min(maxHealth, getHealth() + dealt));
            }
        }

        // Pestilence (Tier II+): AOE around the boss every 4s.
        if (tierNumber >= 2) {
            double aoe = Math.max(1.0, attackDamage * 0.3);
            for (SkyblockPlayer target : nearbyPlayers(instance, getPosition(), 4.5)) {
                damagePlayer(target, aoe, false);
            }
            playSoundAt(instance, getPosition(), "entity.zombie.ambient", 0.8f);
        }

        // Explosive Assault + Thermonuclear (Tier V).
        if (tierNumber >= 5 && now >= nextExplosionAt && !targets.isEmpty()) {
            nextExplosionAt = now + 10_000L;
            SkyblockPlayer target = targets.getFirst();
            pendingExplosions.add(new PendingExplosion(target.getPosition(), now + 1_500L, 4.0, attackDamage * 1.2, false, false));
            target.playSound(Sound.sound(Key.key("entity.tnt.primed"), Sound.Source.PLAYER, 1f, 1f));
        }
        if (tierNumber >= 5 && now >= nextThermonuclearAt) {
            nextThermonuclearAt = now + 30_000L;
            pendingExplosions.add(new PendingExplosion(getPosition(), now + 5_000L, 7.0, attackDamage * 2.5, false, true));
            broadcastNearby("<red>Atoned Horror charges Thermonuclear assault!", 24);
        }
    }

    private void processSpiderSkills(long now) {
        if (now < nextSkillAt) return;
        nextSkillAt = now + 7_000L;
        Instance instance = getInstance();
        if (instance == null) return;

        SkyblockPlayer target = nearestPlayer(instance, 14.0);
        if (target != null) {
            // Backstab: leap behind the target and strike for bonus damage.
            Pos targetPos = target.getPosition();
            Vec direction = targetPos.direction();
            Pos behind = new Pos(targetPos.x() - direction.x() * 2.0, targetPos.y(), targetPos.z() - direction.z() * 2.0);
            teleport(behind).join();
            double[] bonus = {0.20, 0.30, 0.40, 0.60, 0.80};
            double mult = 1.0 + bonus[Math.min(tierNumber, 5) - 1];
            damagePlayer(target, attackDamage * mult, false);
            playSoundAt(instance, getPosition(), "entity.spider.ambient", 1.2f);
        }
    }

    private void processWolfSkills(long now) {
        Instance instance = getInstance();
        if (instance == null) return;

        // Maul: AOE around the boss every 2s; Tier II+ adds True Damage.
        if (now >= nextPulseAt) {
            nextPulseAt = now + 2_000L;
            double dmg = Math.max(1.0, attackDamage * 0.35);
            for (SkyblockPlayer target : nearbyPlayers(instance, getPosition(), 4.5)) {
                damagePlayer(target, dmg, false);
                if (tierNumber >= 2 && trueDamage > 0) {
                    damagePlayer(target, trueDamage, true);
                }
            }
            playSoundAt(instance, getPosition(), "entity.wolf.growl", 0.9f);
        }

        if (now < nextSkillAt) return;
        nextSkillAt = now + 8_000L;

        SkyblockPlayer target = nearestPlayer(instance, 16.0);
        if (target != null) {
            // Ferocious Charge: lunge towards the target.
            double dx = target.getPosition().x() - getPosition().x();
            double dz = target.getPosition().z() - getPosition().z();
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 0.001) {
                setVelocity(new Vec(dx / len * 1.4, 0.3, dz / len * 1.4));
            }
            playSoundAt(instance, getPosition(), "entity.wolf.growl", 1.3f);
        }

        if (tierNumber >= 3 && howlUntil <= 0L) {
            howlUntil = now + 3_000L;
            nextHowlPulseAt = now;
            broadcastNearby("<gray>Sven Packmaster howls!", 16);
        }
    }

    private void processThresholds(long now) {
        double ratio = getHealth() / maxHealth;
        Instance instance = getInstance();
        if (instance == null) return;

        if (slayerType == SlayerType.SPIDER && tierNumber >= 3) {
            if (!web66Triggered && ratio <= 0.66) {
                web66Triggered = true;
                int count = Math.min(4, tierNumber - 2);
                for (int i = 0; i < count; i++) {
                    SlayerMinion.spawnSpiderling(instance, offsetPos(1.5), tierNumber);
                }
                broadcastNearby("<red>Web of Lies! Egg Sacs hatch!", 16);
            }
            if (!web33Triggered && ratio <= 0.33) {
                web33Triggered = true;
                int count = Math.min(4, tierNumber - 2);
                for (int i = 0; i < count; i++) {
                    SlayerMinion.spawnSpiderling(instance, offsetPos(1.5), tierNumber);
                }
                broadcastNearby("<red>Web of Lies! Egg Sacs hatch!", 16);
            }
        }

        if (slayerType == SlayerType.WOLF) {
            if (!pupsSpawned && ratio <= 0.5) {
                pupsSpawned = true;
                int count = Math.clamp(tierNumber, 1, 4);
                for (int i = 0; i < count; i++) {
                    SlayerMinion.spawnAlphaPup(instance, offsetPos(1.5), tierNumber);
                }
                broadcastNearby("<gray>Sven Packmaster calls the Alpha Pups!", 16);
            }
            if (tierNumber >= 5 && !phase66Triggered && ratio <= 0.66) {
                phase66Triggered = true;
                broadcastNearby("<dark_gray>Packmaster Soul dematerializes...", 16);
            }
            if (tierNumber >= 5 && !phase33Triggered && ratio <= 0.33) {
                phase33Triggered = true;
                broadcastNearby("<dark_purple>Packmaster Soul enters Polterage!", 16);
            }
        }
    }

    private Pos offsetPos(double radius) {
        double angle = Math.random() * Math.PI * 2.0;
        return getPosition().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    private List<SkyblockPlayer> nearbyPlayers(Instance instance, Pos center, double radius) {
        List<SkyblockPlayer> result = new ArrayList<>();
        double r2 = radius * radius;
        for (net.minestom.server.entity.Player online : instance.getPlayers()) {
            if (!(online instanceof SkyblockPlayer player)) continue;
            if (player.isRemoved() || player.isDead() || !player.isOnline()) continue;
            GameMode mode = player.getGameMode();
            if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) continue;
            if (player.getPosition().distanceSquared(center) <= r2) result.add(player);
        }
        return result;
    }

    private SkyblockPlayer nearestPlayer(Instance instance, double radius) {
        SkyblockPlayer best = null;
        double bestDist = radius * radius;
        for (net.minestom.server.entity.Player online : instance.getPlayers()) {
            if (!(online instanceof SkyblockPlayer player)) continue;
            if (player.isRemoved() || player.isDead() || !player.isOnline()) continue;
            GameMode mode = player.getGameMode();
            if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) continue;
            double dist = player.getPosition().distanceSquared(getPosition());
            if (dist <= bestDist) {
                bestDist = dist;
                best = player;
            }
        }
        return best;
    }

    private void damagePlayer(SkyblockPlayer target, double raw, boolean trueDamage) {
        if (target == null || target.isDead() || target.isRemoved() || !target.isOnline()) return;
        double reduction = trueDamage ? target.playerStat(Stats.TRUE_DEFENSE) : target.playerStat(Stats.DEFENSE);
        double dealt = reduction > 0 ? raw * (1.0 - reduction / (reduction + 100.0)) : raw;
        dealt = Math.max(1.0, dealt);
        if (target.getInstance() != null) {
            DamageIndicator.spawn(target.getInstance(), target.getPosition(), dealt, false);
        }
        if (target.removeHealth(dealt)) return;
        target.triggerStatus((byte) 2);
    }

    private void playSoundAt(Instance instance, Pos pos, String key, float pitch) {
        Sound sound = Sound.sound(Key.key(key), Sound.Source.HOSTILE, 1.0f, pitch);
        for (net.minestom.server.entity.Player online : instance.getPlayers()) {
            if (online instanceof SkyblockPlayer sp) sp.playSound(sound);
        }
    }

    private void broadcastNearby(String miniMessage, double radius) {
        Instance instance = getInstance();
        if (instance == null) return;
        var component = fun.ascent.common.StringUtility.text(miniMessage);
        for (SkyblockPlayer player : nearbyPlayers(instance, getPosition(), radius)) {
            player.sendMessage(component);
        }
    }

    @Override
    public void onKilledBy() {
        if (resolved) return;
        if (slayerType == SlayerType.SPIDER && tierNumber == 5 && phase == 1) {
            resolved = true;
            rewardsSuppressed = true;
            SlayerManager.handleSpiderPhaseOne(this);
            return;
        }
        resolved = true;
        SlayerManager.handleBossKilled(this);
    }

    @Override
    public String displayName() { return name; }

    @Override
    public int level() { return bossLevel; }

    @Override
    public float baseStat(Stats stat) {
        return switch (stat) {
            case HEALTH -> maxHealth;
            case DAMAGE -> (float) (attackDamage * damageMultiplier);
            case SPEED -> slayerType == SlayerType.SPIDER ? 105f : (slayerType == SlayerType.WOLF ? 100f : 85f);
            case TRUE_DAMAGE -> trueDamage;
            default -> 0f;
        };
    }

    @Override
    public @NonNull List<MobCategory> categories() {
        return List.of(category);
    }

    @Override
    public @NotNull List<GoalSelector> buildGoals() {
        return List.of(new MeleeChaseGoal(this, 2.5, 10));
    }

    @Override
    public @NotNull List<TargetSelector> buildTargets() {
        return List.of(new LastAttackerTarget(this, 48), new NearestPlayerTarget(this, 36));
    }

    @Override
    public long attackCooldown() {
        return switch (slayerType) {
            case ZOMBIE -> 1_000L;
            case SPIDER -> 650L;
            case WOLF -> 800L;
        };
    }

    @Override
    public double combatXpReward() {
        return rewardsSuppressed ? 0.0 : 5.0;
    }

    @Override
    public double coinsReward() {
        return rewardsSuppressed ? 0.0 : 1.0;
    }

    @Override
    public int xpOrbReward() {
        return rewardsSuppressed ? 0 : 1;
    }

    @Override
    public @Nullable DropTable dropTable() {
        return null;
    }
}
