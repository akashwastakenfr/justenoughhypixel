package fun.ascent.skyblock.player.combat;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.events.EventManager;
import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.actionbar.ActionBar;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.event.entity.EntityAttackEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CombatListener {

    private static final Map<UUID, Long> attackCooldowns = new ConcurrentHashMap<>();
    
    public static final java.util.Set<UUID> damagedMobs = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Integer> lethalityStacks = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> mobHitCounts = new ConcurrentHashMap<>();

    public static int incrementLethality(UUID mobUuid) {
        return lethalityStacks.merge(mobUuid, 1, (old, val) -> Math.min(4, old + 1));
    }

    public static int getHitCount(UUID mobUuid) {
        return mobHitCounts.getOrDefault(mobUuid, 0);
    }

    public static void incrementHitCount(UUID mobUuid) {
        mobHitCounts.merge(mobUuid, 1, (old, val) -> old + 1);
    }

    public static void cleanMobData(UUID mobUuid) {
        damagedMobs.remove(mobUuid);
        lethalityStacks.remove(mobUuid);
        mobHitCounts.remove(mobUuid);
    }

    public static void register() {
        EventManager.registerEvent(new SEvent<EntityAttackEvent>() {
            @Override
            public void onEvent(EntityAttackEvent event) {
                if (event.getEntity() instanceof SkyblockPlayer player) {
                    dispatchLeftClickAbility(player);
                    if (event.getTarget() instanceof SkyblockMobEntity mob) {
                        handlePlayerHitsMob(player, mob);
                    }
                }
                if (event.getEntity() instanceof SkyblockMobEntity mob
                        && event.getTarget() instanceof SkyblockPlayer player) {
                    handleMobHitsPlayer(mob, player);
                }
            }
        });
    }

    /** Melee reach = Swing Range stat (base 3, cap 15 blocks) measured from eye to mob hitbox. */
    public static boolean withinSwingRange(SkyblockPlayer player, SkyblockMobEntity mob) {
        double reach = Math.max(3.0, playerStat(player, Stats.SWING_RANGE));
        double eyeX = player.getPosition().x();
        double eyeY = player.getPosition().y() + 1.62;
        double eyeZ = player.getPosition().z();
        double tx = mob.getPosition().x();
        double ty = mob.getPosition().y() + mob.getBoundingBox().height() / 2.0;
        double tz = mob.getPosition().z();
        double dx = tx - eyeX, dy = ty - eyeY, dz = tz - eyeZ;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz) - mob.getBoundingBox().width() / 2.0;
        return dist <= reach + 0.15;
    }

    /**
     * Routes left-click attacks to {@link fun.ascent.skyblock.item.items.ItemDefinition#onLeftClick}
     * for items whose displayed ability is LEFT_CLICK (Terminator Salvation, Machine Gun
     * Shortbow Rapid Fire). Right-click abilities are handled by PlayerItemUseEvent.
     */
    private static void dispatchLeftClickAbility(SkyblockPlayer player) {
        net.minestom.server.item.ItemStack held = player.getEquipment(net.minestom.server.entity.EquipmentSlot.MAIN_HAND);
        if (held == null || held.isAir()) return;
        if (!fun.ascent.skyblock.item.ItemNBT.isSkyblockItem(held)) return;
        String itemId = fun.ascent.skyblock.item.ItemNBT.getItemId(held);
        fun.ascent.skyblock.item.items.ItemDefinition definition =
                fun.ascent.skyblock.item.items.ItemDefinitions.get(itemId);
        if (definition == null) return;
        fun.ascent.skyblock.item.ItemAbility ability = definition.ability();
        if (ability == null || ability.abilityType() != fun.ascent.skyblock.item.ItemAbility.AbilityType.LEFT_CLICK) return;
        definition.onLeftClick(player);
    }

    private static void handlePlayerHitsMob(SkyblockPlayer player, SkyblockMobEntity mob) {
        if (mob.isDead()) return;
        if (!withinSwingRange(player, mob)) return;

        long now = System.currentTimeMillis();
        
        double attackSpeed = playerStat(player, Stats.ATTACK_SPEED);
        long attackCooldownMs = attackCooldownMs(attackSpeed);
        
        if (now - attackCooldowns.getOrDefault(player.getUuid(), 0L) < attackCooldownMs) return;
        attackCooldowns.put(player.getUuid(), now);

        net.minestom.server.item.ItemStack held = player.getEquipment(net.minestom.server.entity.EquipmentSlot.MAIN_HAND);
        boolean isFirstHit = damagedMobs.add(mob.getUuid());

        CombatCalculator.CombatResult result = CombatCalculator.playerHitsMob(player, mob, held, isFirstHit);

        player.playSound(Sound.sound(
                Key.key("entity." + mob.getEntityType().name().toLowerCase().replace("minecraft:", "") + ".hurt"),
                Sound.Source.PLAYER, 1f, 1f
        ), Sound.Emitter.self());

        if (mob.getInstance() != null) {
            DamageIndicator.spawn(mob.getInstance(), mob.getPosition(), result.damage(), result.isCrit());
        }

        mob.damage(new Damage(DamageType.PLAYER_ATTACK, player, player, player.getPosition(), result.damageFloat()));

        if (!mob.isDead() && mob.getInstance() != null) {
            int knockbackLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.KNOCKBACK);
            if (knockbackLevel > 0) {
                double dx = mob.getPosition().x() - player.getPosition().x();
                double dz = mob.getPosition().z() - player.getPosition().z();
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len > 0.001) {
                    double strength = 0.6 + knockbackLevel * 0.45;
                    mob.setVelocity(new net.minestom.server.coordinate.Vec(dx / len * strength, 0.35, dz / len * strength));
                }
            }

            int fireAspectLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.FIRE_ASPECT);
            if (fireAspectLevel > 0) {
                double burnDamage = fireAspectLevel * 5.0;
                for (int tick = 1; tick <= 3; tick++) {
                    net.minestom.server.MinecraftServer.getSchedulerManager().buildTask(() -> {
                        if (mob.isDead() || mob.isRemoved() || mob.getInstance() == null) return;
                        mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), (float) burnDamage));
                        if (mob.getInstance() != null) {
                            DamageIndicator.spawn(mob.getInstance(), mob.getPosition().add(0, 0.6, 0), burnDamage, false);
                        }
                    }).delay(net.minestom.server.timer.TaskSchedule.tick(tick * 20)).schedule();
                }
            }
        }

        int lifeStealLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.LIFE_STEAL);
        if (lifeStealLevel > 0) {
            double maxHealth = player.maxStat(Stats.HEALTH);
            double healAmount = maxHealth * (0.005 * lifeStealLevel);
            if (healAmount > 0) {
                player.addHealing(healAmount);
                player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 0.4f, 1.4f), Sound.Emitter.self());
                ActionBar.of(player.getUuid()).addReplacement(
                        ActionBar.Section.HEALTH,
                        "<green>+" + Math.round(healAmount) + "❤ (Life Steal)",
                        20, 10
                );
            }
        }

        if (result.isCrit()) {
            int syphonLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.SYPHON);
            if (syphonLevel > 0) {
                double critDamage = playerStat(player, Stats.CRITICAL_DAMAGE);
                double multiplier = critDamage / 10.0;
                double maxHealth = player.maxStat(Stats.HEALTH);
                double healAmount = maxHealth * (0.001 * syphonLevel) * multiplier;
                if (healAmount > 0) {
                    player.addHealing(healAmount);
                    player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 0.4f, 1.4f), Sound.Emitter.self());
                    ActionBar.of(player.getUuid()).addReplacement(
                            ActionBar.Section.HEALTH,
                            "<green>+" + Math.round(healAmount) + "❤ (Syphon)",
                            20, 10
                    );
                }
            }
        }

        int thunderlordLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.THUNDERLORD);
        if (thunderlordLevel > 0) {
            int currentHits = getHitCount(mob.getUuid()) + 1;
            if (currentHits % 3 == 0) {
                double magicDmg = thunderlordLevel * 100.0;
                mob.damage(new Damage(DamageType.MAGIC, player, player, player.getPosition(), (float) magicDmg));
                if (mob.getInstance() != null) {
                    net.minestom.server.entity.Entity lightning = new net.minestom.server.entity.Entity(net.minestom.server.entity.EntityType.LIGHTNING_BOLT);
                    lightning.setInstance(mob.getInstance(), mob.getPosition());
                }
                player.playSound(Sound.sound(Key.key("entity.lightning_bolt.thunder"), Sound.Source.PLAYER, 0.4f, 1.2f), Sound.Emitter.self());
            }
        }

        int cleaveLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.CLEAVE);
        if (cleaveLevel > 0 && mob.getInstance() != null) {
            double cleaveDamage = result.damage() * (cleaveLevel * 0.03);
            if (cleaveDamage > 0) {
                mob.getInstance().getNearbyEntities(mob.getPosition(), 3.0).stream()
                        .filter(e -> e instanceof SkyblockMobEntity && !e.equals(mob))
                        .forEach(e -> {
                            SkyblockMobEntity targetMob = (SkyblockMobEntity) e;
                            targetMob.damage(new Damage(DamageType.PLAYER_ATTACK, player, player, player.getPosition(), (float) cleaveDamage));
                            DamageIndicator.spawn(targetMob.getInstance(), targetMob.getPosition(), cleaveDamage, false);
                        });
            }
        }

        if (mob.isDead()) {
            net.minestom.server.MinecraftServer.getGlobalEventHandler().call(new fun.ascent.skyblock.events.PlayerKillMobEvent(player, mob));
            int scavengerLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.SCAVENGER);
            if (scavengerLevel > 0) {
                double extraCoins = scavengerLevel * 1.5;
                player.addCoins(extraCoins);
                player.sendMessage(fun.ascent.common.StringUtility.text("<gold>+ " + extraCoins + " Coins (Scavenger)"));
            }

            int vampirismLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.VAMPIRISM);
            if (vampirismLevel > 0) {
                double maxHealth = player.maxStat(Stats.HEALTH);
                double healAmount = (maxHealth - player.getCurrentHealth()) * (vampirismLevel * 0.01);
                if (healAmount > 0) {
                    player.addHealing(healAmount);
                    player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 0.4f, 1.4f), Sound.Emitter.self());
                    ActionBar.of(player.getUuid()).addReplacement(
                            ActionBar.Section.HEALTH,
                            "<green>+" + Math.round(healAmount) + "❤ (Vampirism)",
                            20, 10
                    );
                }
            }
        }

        incrementHitCount(mob.getUuid());

        double ferocity = playerStat(player, Stats.FEROCITY);
        if (ferocity > 0) {
            int extraAttacks = (int) (ferocity / 100);
            double extraAttackChance = (ferocity % 100) / 100.0;

            for (int i = 0; i < extraAttacks; i++) {
                triggerFerocityStrike(player, mob, result, held);
            }
            if (Math.random() < extraAttackChance) {
                triggerFerocityStrike(player, mob, result, held);
            }
        }
    }

    private static void triggerFerocityStrike(SkyblockPlayer player, SkyblockMobEntity mob, CombatCalculator.CombatResult result, net.minestom.server.item.ItemStack held) {
        if (mob.isDead()) return;

        net.minestom.server.coordinate.Pos offsetPos = mob.getPosition().add(
                (Math.random() - 0.5) * 0.5,
                0.2 + Math.random() * 0.3,
                (Math.random() - 0.5) * 0.5
        );

        if (mob.getInstance() != null) {
            DamageIndicator.spawn(mob.getInstance(), offsetPos, result.damage(), result.isCrit());
        }

        player.playSound(Sound.sound(
                Key.key("entity.player.attack.sweep"),
                Sound.Source.PLAYER, 0.85f, 1.4f
        ), Sound.Emitter.self());

        mob.damage(new Damage(DamageType.PLAYER_ATTACK, player, player, player.getPosition(), result.damageFloat()));

        if (mob.isDead()) {
            net.minestom.server.MinecraftServer.getGlobalEventHandler().call(new fun.ascent.skyblock.events.PlayerKillMobEvent(player, mob));
            int scavengerLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.SCAVENGER);
            if (scavengerLevel > 0) {
                double extraCoins = scavengerLevel * 1.5;
                player.addCoins(extraCoins);
                player.sendMessage(fun.ascent.common.StringUtility.text("<gold>+ " + extraCoins + " Coins (Scavenger)"));
            }

            int vampirismLevel = fun.ascent.skyblock.enchantment.EnchantmentNBT.getEnchantmentLevel(held, fun.ascent.skyblock.enchantment.EnchantmentRegistry.VAMPIRISM);
            if (vampirismLevel > 0) {
                double maxHealth = player.maxStat(Stats.HEALTH);
                double healAmount = (maxHealth - player.getCurrentHealth()) * (vampirismLevel * 0.01);
                if (healAmount > 0) {
                    player.addHealing(healAmount);
                    player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 0.4f, 1.4f), Sound.Emitter.self());
                    ActionBar.of(player.getUuid()).addReplacement(
                            ActionBar.Section.HEALTH,
                            "<green>+" + Math.round(healAmount) + "❤ (Vampirism)",
                            20, 10
                    );
                }
            }
        }
    }

    private static void handleMobHitsPlayer(SkyblockMobEntity mob, SkyblockPlayer player) {
        if (!mob.tryAttack()) return;

        double rawDamage = Math.max(0.0, mob.baseStat(Stats.DAMAGE))
                + Math.max(0.0, mob.baseStat(Stats.TRUE_DAMAGE));
        if (rawDamage <= 0) return;
        double actualDamage = CombatCalculator.mobHitsPlayer(mob, player).damage();

        if (player.getInstance() != null) {
            DamageIndicator.spawn(player.getInstance(), player.getPosition(), actualDamage, false);
        }

        if (player.removeHealth(actualDamage)) return;
        player.triggerStatus((byte) 2);
        double npngDefense = fun.ascent.skyblock.enchantment.EnchantmentEffects.noPainNoGainDefense(player);
        if (npngDefense > 0) {
            player.applyEffect("no_pain_no_gain", Map.of(Stats.DEFENSE, npngDefense), 5);
        }

        double dx = player.getPosition().x() - mob.getPosition().x();
        double dz = player.getPosition().z() - mob.getPosition().z();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist > 0.0) {
            double kx = dx / dist;
            double kz = dz / dist;
            player.setVelocity(new net.minestom.server.coordinate.Vec(kx * 4.5, 3.0, kz * 4.5));
        } else {
            player.setVelocity(new net.minestom.server.coordinate.Vec(0.0, 3.0, 4.5));
        }

        double absorbed = rawDamage - actualDamage;
        if (absorbed > 0) {
            ActionBar.of(player.getUuid()).addReplacement(
                    ActionBar.Section.DEFENSE,
                    "<green>+" + String.format("%,d", Math.round(absorbed)) + "❈",
                    20, 10
            );
        }
    }

    /** Attack speed stat -> melee cooldown in ms (0 -> 500ms, 100 -> 250ms). */
    public static long attackCooldownMs(double attackSpeed) {
        double speed = Math.max(0.0, Math.min(100.0, attackSpeed));
        return Math.max(1L, (long) (500.0 / (1.0 + speed / 100.0)));
    }

    private static double playerStat(SkyblockPlayer player, Stats stat) {
        return player.playerStat(stat);
    }
}
