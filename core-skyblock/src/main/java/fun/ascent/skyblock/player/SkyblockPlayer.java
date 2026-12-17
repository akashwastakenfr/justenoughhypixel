package fun.ascent.skyblock.player;

import fun.ascent.database.PlayerRepository;
import fun.ascent.skyblock.enchantment.EnchantmentNBT;
import fun.ascent.skyblock.enchantment.EnchantmentRegistry;
import fun.ascent.skyblock.enchantment.EnchantmentEffects;
import fun.ascent.skyblock.hotm.HotmData;
import fun.ascent.skyblock.player.actionbar.ActionBar;
import fun.ascent.skyblock.player.actionbar.ActionBarManager;
import fun.ascent.skyblock.player.level.SkyblockLevel;
import fun.ascent.skyblock.player.profiles.ProfileManager;
import fun.ascent.skyblock.player.profiles.ProfilePlayer;
import fun.ascent.skyblock.player.profiles.SkyblockProfile;
import fun.ascent.skyblock.player.skill.PlayerSkillData;
import fun.ascent.skyblock.player.stats.Stat;
import fun.ascent.skyblock.player.stats.Stats;
import fun.ascent.skyblock.shop.PlayerShopData;
import lombok.Getter;
import net.kyori.adventure.key.Key;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.item.ItemStack;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.network.player.GameProfile;
import net.minestom.server.network.player.PlayerConnection;
import net.minestom.server.tag.Tag;
import net.minestom.server.timer.ExecutionType;
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;
import fun.ascent.skyblock.world.WorldHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.kyori.adventure.sound.Sound;

import java.util.*;
import fun.ascent.skyblock.item.SkyblockItem;
import net.minestom.server.coordinate.Pos;

@Getter
public class SkyblockPlayer extends Player {

    private static final Logger LOGGER = LoggerFactory.getLogger(SkyblockPlayer.class);

    private final Map<UUID, SkyblockProfile> playerProfiles = new HashMap<>();
    private SkyblockProfile activeProfile;
    private ProfilePlayer activeProfileData;

    private double currentHealth;
    private double currentMana;
    private double currentAbsorption;
    private double lastMaxAbsorption;
    private final PlayerShopData shoppingData = new PlayerShopData();

    private final Map<String, Map<Stats, Double>> statEffects = new HashMap<>();
    private final Map<String, Long> effectExpiries = new HashMap<>();
    private final Map<String, Task> effectTasks = new HashMap<>();
    private final Map<String, Long> abilityCooldowns = new HashMap<>();
    private boolean dungeonPausedOverride = false;
    private boolean etherwarpDisabled = false;
    private boolean godPotionVanillaApplied = false;
    private Double lastVanillaMaxHealth;
    private Float lastVanillaHealth;
    private Float lastVanillaAbsorption;
    private static final String[] GOD_POTION_VANILLA_KEYS = {
            "jump_boost", "night_vision", "water_breathing", "speed", "regeneration",
            "strength", "resistance", "haste", "absorption"
    };
    private static final int[] GOD_POTION_VANILLA_AMPS = {3, 0, 5, 7, 8, 7, 7, 3, 7};

    public static final Tag<UUID> sbProfileID = Tag.UUID("profile_id");
    public static final Tag<Boolean> FIRST_TIME_JOIN_TAG = Tag.Boolean("first_time_join").defaultValue(false);

    public SkyblockPlayer(PlayerConnection playerConnection, GameProfile gameProfile) {
        super(playerConnection, gameProfile);
        this.currentHealth = Stats.HEALTH.getBaseStat();
        this.currentMana = Stats.MANA.getBaseStat();
        loadProfiles();

        boolean hasPlayedBefore = PlayerRepository.getField(getUuid(), "skyblock.has_played_before", false);
        if (!hasPlayedBefore) {
            setTag(FIRST_TIME_JOIN_TAG, true);
            PlayerRepository.setField(getUuid(), "skyblock.has_played_before", true);
        }

        if (playerProfiles.isEmpty()) {
            SkyblockProfile profile = ProfileManager.createProfile(this);
            addProfile(profile);
        }
    }

    @Override
    public boolean damage(@NotNull Damage damage) {
        if (isDead() || damage == null || damage.getAmount() <= 0) return false;
        double max = maxStat(Stats.HEALTH);
        if (max <= 0) return false;
        // Vanilla damage is converted to SkyBlock health scale instead of being swallowed.
        double skyblockDamage = damage.getAmount() * (max / 20.0);
        removeHealth(skyblockDamage);
        return true;
    }

    public void loadProfiles() {
        ProfileManager.loadProfilesForPlayer(this);
        String lastProfileId = PlayerRepository.getField(getUuid(), "skyblock.last_profile_id", null);
        UUID target = null;
        if (lastProfileId != null) {
            try {
                target = UUID.fromString(lastProfileId);
            } catch (Exception e) {
                LOGGER.warn("Invalid last_profile_id '{}' for {}; falling back to first profile", lastProfileId, getUuid());
                target = null;
            }
            if (target == null || !playerProfiles.containsKey(target)) {
                target = null;
                try {
                    PlayerRepository.removeField(getUuid(), "skyblock.last_profile_id");
                } catch (Exception ignored) {}
            }
        }
        if (target != null) {
            setActiveProfile(target);
        } else if (!playerProfiles.isEmpty()) {
            setActiveProfile(playerProfiles.keySet().iterator().next());
        }
    }

    public void addProfile(SkyblockProfile profile) {
        playerProfiles.put(profile.profileID, profile);
    }

    public void setActiveProfile(UUID profileID) {
        SkyblockProfile target = playerProfiles.get(profileID);
        if (target == null) {
            if (playerProfiles.isEmpty()) return;
            target = playerProfiles.values().iterator().next();
            profileID = target.profileID;
        }
        // Detach previous profile player from this player before switching.
        if (this.activeProfileData != null) {
            this.activeProfileData.skyblockPlayer = null;
        }
        if (this.activeProfile != null && this.activeProfile != target) {
            for (ProfilePlayer old : this.activeProfile.profilePlayers) {
                if (old.skyblockPlayer == this) old.skyblockPlayer = null;
            }
        }
        this.activeProfileData = null;
        this.activeProfile = target;

        ProfilePlayer found = null;
        for (ProfilePlayer pp : target.profilePlayers) {
            if (pp.playerUUID != null && pp.playerUUID.equals(getUuid())) {
                found = pp;
                break;
            }
        }
        if (found == null) {
            LOGGER.warn("No ProfilePlayer entry for {} in profile {}", getUuid(), target.profileID);
            return;
        }
        this.activeProfileData = found;
        found.skyblockPlayer = this;

        getInventory().clear();
        setEquipment(EquipmentSlot.BOOTS, ItemStack.AIR);
        setEquipment(EquipmentSlot.LEGGINGS, ItemStack.AIR);
        setEquipment(EquipmentSlot.CHESTPLATE, ItemStack.AIR);
        setEquipment(EquipmentSlot.HELMET, ItemStack.AIR);
        setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.AIR);
        setEquipment(EquipmentSlot.OFF_HAND, ItemStack.AIR);

        found.getDataHandler().syncToPlayer(this);
        found.ensureLevelStatRewards();
        updatePlayer();
        this.currentHealth = maxStat(Stats.HEALTH);
        this.currentMana = maxMana();
        this.lastMaxAbsorption = 0;
        this.currentAbsorption = playerStat(Stats.ABSORPTION);
        this.lastMaxAbsorption = this.currentAbsorption;
        syncVanillaHealth();

        setTag(sbProfileID, this.activeProfile.profileID);
        PlayerRepository.setField(getUuid(), "skyblock.last_profile_id", profileID.toString());
        this.activeProfile.claimInterest(this);
    }

    public void updatePlayer() {
        if (this.activeProfile == null || this.activeProfileData == null) return;
        this.activeProfileData.updateStats();
        double maxHp = maxStat(Stats.HEALTH);
        double maxMana = maxMana();
        this.currentHealth = Math.min(currentHealth, maxHp);
        this.currentMana = Math.min(currentMana, maxMana);
        // Absorption changes with effects/equipment: newly added max absorption fills the shield,
        // removed max absorption clamps it.
        double maxAbs = Math.max(0.0, playerStat(Stats.ABSORPTION));
        if (maxAbs > lastMaxAbsorption) {
            currentAbsorption += maxAbs - lastMaxAbsorption;
        }
        currentAbsorption = Math.max(0.0, Math.min(currentAbsorption, maxAbs));
        lastMaxAbsorption = maxAbs;
        syncVanillaHealth(maxHp);
        ActionBarManager.refreshDisplay(this, maxHp, playerStat(Stats.DEFENSE), maxMana);
    }

    /** Hypixel dynamic heart count: 10 hearts below 125 HP up to 20 hearts at 1250+ HP. */
    public static int heartsForMaxHealth(double maxHealth) {
        if (maxHealth < 125) return 10;
        if (maxHealth < 165) return 11;
        if (maxHealth < 230) return 12;
        if (maxHealth < 300) return 13;
        if (maxHealth < 400) return 14;
        if (maxHealth < 500) return 15;
        if (maxHealth < 650) return 16;
        if (maxHealth < 800) return 17;
        if (maxHealth < 1000) return 18;
        if (maxHealth < 1250) return 19;
        return 20;
    }

    public static float vanillaMaxHealthFor(double maxHealth) {
        return heartsForMaxHealth(maxHealth) * 2f;
    }

    /** Maps SkyBlock health onto vanilla health points based on dynamic heart count. */
    public static float vanillaHealthFor(double current, double max) {
        if (max <= 0) return 0f;
        float vanillaMax = vanillaMaxHealthFor(max);
        return (float) Math.max(0.0, Math.min(vanillaMax, (Math.max(0.0, current) / max) * vanillaMax));
    }

    /** Maps SkyBlock Absorption onto vanilla absorption hearts (0..vanilla max). */
    public static float vanillaAbsorptionFor(double absorption, double max) {
        if (max <= 0) return 0f;
        float vanillaMax = vanillaMaxHealthFor(max);
        return (float) Math.max(0.0, Math.min(vanillaMax, (Math.max(0.0, absorption) / max) * vanillaMax));
    }

    /** Keeps vanilla MAX_HEALTH, hearts and absorption in sync with SkyBlock current/max health. */
    public void syncVanillaHealth() {
        if (this.activeProfileData == null) return;
        syncVanillaHealth(maxStat(Stats.HEALTH));
    }

    private void syncVanillaHealth(double max) {
        if (this.activeProfileData == null) return;
        // Profile loading runs during configuration/login before the player has an instance/connection state.
        if (!isOnline() || getInstance() == null) return;
        double current = Math.min(currentHealth, max);
        double vanillaMax = vanillaMaxHealthFor(max);
        var maxHealthAttr = getAttribute(net.minestom.server.entity.attribute.Attribute.MAX_HEALTH);
        if (maxHealthAttr != null && (lastVanillaMaxHealth == null || Math.abs(lastVanillaMaxHealth - vanillaMax) > 1e-6)) {
            maxHealthAttr.setBaseValue(vanillaMax);
            lastVanillaMaxHealth = vanillaMax;
        }
        float health = vanillaHealthFor(current, max);
        if (lastVanillaHealth == null || Float.compare(lastVanillaHealth, health) != 0) {
            setHealth(health);
            lastVanillaHealth = health;
        }
        float absorption = vanillaAbsorptionFor(currentAbsorption, max);
        if (lastVanillaAbsorption == null || Float.compare(lastVanillaAbsorption, absorption) != 0) {
            setAdditionalHearts(absorption);
            lastVanillaAbsorption = absorption;
        }
    }

    public void addHealth(double amount) {
        if (amount <= 0) return;
        currentHealth = Math.min(currentHealth + amount, maxStat(Stats.HEALTH));
        syncVanillaHealth();
        ActionBarManager.refreshDisplay(this);
    }

    /**
     * Self-healing from abilities/enchants: multiplied by Vitality and Mending
     * (both base 100 => x1). Natural regeneration applies Vitality separately.
     */
    public void addHealing(double baseAmount) {
        if (baseAmount <= 0) return;
        double vitality = Math.max(0.0, playerStat(Stats.VITALITY)) / 100.0;
        double mending = Math.max(0.0, playerStat(Stats.MENDING)) / 100.0;
        addHealth(baseAmount * vitality * mending);
    }

    public void setAbsorptionShield(double amount) {
        double maxAbs = Math.max(0.0, playerStat(Stats.ABSORPTION));
        currentAbsorption = Math.max(0.0, Math.min(amount, maxAbs));
        lastMaxAbsorption = maxAbs;
        syncVanillaHealth();
        ActionBarManager.refreshDisplay(this);
    }

    public boolean removeHealth(double amount) {
        if (amount <= 0) return false;
        double remaining = amount;
        if (currentAbsorption > 0) {
            double absorbed = Math.min(currentAbsorption, remaining);
            currentAbsorption -= absorbed;
            remaining -= absorbed;
        }
        if (remaining > 0) {
            currentHealth = Math.max(0, currentHealth - remaining);
        }
        if (currentHealth <= 0) {
            kill();
            return true;
        }
        syncVanillaHealth();
        ActionBarManager.refreshDisplay(this);
        return false;
    }

    @Override
    public void kill() {
        this.currentHealth = maxStat(Stats.HEALTH);
        this.currentMana = maxMana();
        this.currentAbsorption = Math.max(0.0, playerStat(Stats.ABSORPTION));
        this.lastMaxAbsorption = this.currentAbsorption;
        syncVanillaHealth();

        Pos respawnPos = getRespawnPoint();

        teleport(respawnPos);
        triggerStatus((byte) 2);

        playSound(Sound.sound(Key.key("entity.player.death"), Sound.Source.PLAYER, 1.0f, 1.0f), Sound.Emitter.self());

        sendMessage("§c☠ §7You died!");
        if (isDungeonPaused()) {
            clearEffect("dungeon_potion");
        }

        if (activeProfileData != null) {
            boolean hasActiveCookie = activeProfileData.boosterCookieExpires > System.currentTimeMillis();
            if (!hasActiveCookie) {
                double coins = activeProfileData.playerCoins;
                if (coins > 0) {
                    double bankSaved = EnchantmentEffects.bankSavePercent(this);
                    double lost = (coins / 2.0) * (1.0 - bankSaved);
                    removeCoins(lost);
                    sendMessage("§cYou died and lost " + String.format("%,.1f", lost) + " coins!"
                            + (bankSaved > 0 ? " §6(Bank §7saved " + Math.round(bankSaved * 100) + "%§6)" : ""));
                }
            } else {
                sendMessage("§aSaved by Booster Cookie! Kept all your coins!");
            }
        }
    }

    public void addMana(double amount) {
        currentMana = Math.min(currentMana + amount, maxMana());
    }

    /** Mana cap = 100 base Mana + Intelligence. */
    public double maxMana() {
        return maxStat(Stats.MANA);
    }

    /** EHP = Health * (Defense + 100) / 100. */
    public double getEffectiveHealth() {
        return maxStat(Stats.HEALTH) * (maxStat(Stats.DEFENSE) + 100.0) / 100.0;
    }

    public boolean consumeMana(double amount) {
        if (currentMana < amount) {
            ActionBar.of(getUuid()).addReplacement(
                    ActionBar.Section.MANA, "<red><bold>NOT ENOUGH MANA", 40, 10);
            return false;
        }
        currentMana -= amount;
        return true;
    }

    private Map<Stats, Double> getItemStats(ItemStack stack) {
        if (stack == null || stack.isAir()) return Collections.emptyMap();
        SkyblockItem sbItem = SkyblockItem.fromStack(stack);
        return sbItem != null ? sbItem.getTotalStats() : Collections.emptyMap();
    }

    private double calculateRawStat(Stats stat) {
        if (stat == Stats.MANA) {
            return Stats.MANA.getBaseStat() + calculateRawStat(Stats.INTELLIGENCE);
        }
        if (activeProfileData == null) return stat.getBaseStat();
        Stat entry = activeProfileData.stats.get(stat.name().toLowerCase());
        double base = entry != null ? entry.getCurValue() : stat.getBaseStat();
        boolean suppressGodPotion = isDungeonPaused();
        boolean miningSpeedArea = isInDungeon() || isInDungeonHub();
        double bonus = statEffects.entrySet().stream()
                .filter(effect -> !(suppressGodPotion && "god_potion".equals(effect.getKey())))
                .filter(effect -> !("god_potion".equals(effect.getKey())
                        && stat == Stats.MINING_SPEED && !miningSpeedArea))
                .mapToDouble(effect -> effect.getValue().getOrDefault(stat, 0.0))
                .sum();

        for (EquipmentSlot slot : List.of(
                EquipmentSlot.HELMET,
                EquipmentSlot.CHESTPLATE,
                EquipmentSlot.LEGGINGS,
                EquipmentSlot.BOOTS)) {
            ItemStack armorPiece = getEquipment(slot);
            if (!armorPiece.isAir()) {
                Map<Stats, Double> itemStats = getItemStats(armorPiece);
                bonus += itemStats.getOrDefault(stat, 0.0);

                if (stat == Stats.HEALTH) {
                    int growthLevel = EnchantmentNBT.getEnchantmentLevel(
                            armorPiece, EnchantmentRegistry.GROWTH);
                    bonus += EnchantmentEffects.growthHealth(growthLevel);
                }
                if (stat == Stats.DEFENSE) {
                    int protLevel = EnchantmentNBT.getEnchantmentLevel(
                            armorPiece, EnchantmentRegistry.PROTECTION);
                    bonus += protLevel * 4.0;
                }
                if (stat == Stats.HEALTH_REGEN) {
                    bonus += EnchantmentNBT.getEnchantmentLevel(
                            armorPiece, EnchantmentRegistry.REJUVENATE) * 5.0;
                }
                if (stat == Stats.TRUE_DEFENSE) {
                    bonus += EnchantmentNBT.getEnchantmentLevel(
                            armorPiece, EnchantmentRegistry.TRUE_PROTECTION) * 5.0;
                }
                if (stat == Stats.SPEED && slot == EquipmentSlot.BOOTS) {
                    bonus += EnchantmentNBT.getEnchantmentLevel(
                            armorPiece, EnchantmentRegistry.SUGAR_RUSH) * 2.0;
                }
                if (stat == Stats.INTELLIGENCE) {
                    if (slot == EquipmentSlot.HELMET) {
                        bonus += EnchantmentNBT.getEnchantmentLevel(
                                armorPiece, EnchantmentRegistry.BIG_BRAIN) * 5.0;
                    }
                    bonus += EnchantmentNBT.getEnchantmentLevel(
                            armorPiece, EnchantmentRegistry.WISDOM) * 100.0;
                }
            }
        }

        ItemStack mainHand = getEquipment(EquipmentSlot.MAIN_HAND);
        if (!mainHand.isAir()) {
            Map<Stats, Double> itemStats = getItemStats(mainHand);
            bonus += itemStats.getOrDefault(stat, 0.0);
        }

        return base + bonus;
    }

    public double maxStat(Stats stat) {
        return stat.applyCap(calculateRawStat(stat));
    }

    public void applyEffect(String effectId, Map<Stats, Double> bonuses, int durationSeconds) {
        Task existing = effectTasks.remove(effectId);
        if (existing != null) existing.cancel();
        statEffects.put(effectId, bonuses);
        long expiry = System.currentTimeMillis() + durationSeconds * 1000L;
        effectExpiries.put(effectId, expiry);
        if ("god_potion".equals(effectId)) {
            if (!isDungeonPaused()) {
                applyGodPotionVanillaEffects(durationSeconds);
            } else {
                clearGodPotionVanillaEffects();
            }
            try {
                PlayerRepository.setField(getUuid(), "skyblock.god_potion_expires", expiry);
            } catch (Exception ignored) {}
        }
        updatePlayer();
        if ("god_potion".equals(effectId)) {
            scheduleGodPotionTicker(effectId);
        } else {
            Task task = MinecraftServer.getSchedulerManager()
                    .buildTask(() -> removeEffect(effectId))
                    .delay(TaskSchedule.seconds(durationSeconds))
                    .schedule();
            effectTasks.put(effectId, task);
        }
    }

    private void removeEffect(String effectId) {
        statEffects.remove(effectId);
        effectExpiries.remove(effectId);
        effectTasks.remove(effectId);
        if ("god_potion".equals(effectId)) {
            clearGodPotionVanillaEffects();
            try {
                PlayerRepository.removeField(getUuid(), "skyblock.god_potion_expires");
            } catch (Exception ignored) {}
        }
        updatePlayer();
    }

    /** Public effect removal used by dungeon transitions (e.g. clear Dungeon Potion on leave). */
    public void clearEffect(String effectId) {
        Task task = effectTasks.remove(effectId);
        if (task != null) task.cancel();
        statEffects.remove(effectId);
        effectExpiries.remove(effectId);
        if ("god_potion".equals(effectId)) {
            clearGodPotionVanillaEffects();
            try {
                PlayerRepository.removeField(getUuid(), "skyblock.god_potion_expires");
            } catch (Exception ignored) {}
        }
        updatePlayer();
    }

    /** Cancels all scheduled effect tickers (called on disconnect/server switch to prevent leaks). */
    public void cancelEffectTasks() {
        for (Task task : effectTasks.values()) {
            if (task != null) {
                try {
                    task.cancel();
                } catch (Exception ignored) {}
            }
        }
        effectTasks.clear();
    }

    /**
     * God Potion timer ticker. Hypixel pauses God Potion duration while inside
     * The Catacombs (dungeon instances) — the effect is suspended there and the
     * remaining time is frozen; it stays fully active in the Dungeon Hub.
     */
    private void scheduleGodPotionTicker(String effectId) {
        final long[] lastPersist = {0L};
        final long[] lastTick = {System.currentTimeMillis()};
        Task task = MinecraftServer.getSchedulerManager().submitTask(() -> {
            long now = System.currentTimeMillis();
            long delta = Math.max(0L, now - lastTick[0]);
            lastTick[0] = now;
            if (!"god_potion".equals(effectId) || !statEffects.containsKey(effectId)) {
                return TaskSchedule.stop();
            }
            long expiry = effectExpiries.getOrDefault(effectId, 0L);
            boolean paused = isDungeonPaused();
            // Hypixel: timer is frozen (effect stays active) on Private Island;
            // in The Catacombs both the timer and the effect are suspended.
            boolean freezeTimer = paused || isInPrivateIsland();
            syncGodPotionVanillaPause(paused);
            if (freezeTimer) {
                // Wall-clock delta avoids drift when scheduler ticks are late/fast.
                long newExpiry = expiry + delta;
                effectExpiries.put(effectId, newExpiry);
                if (now - lastPersist[0] >= 5000L) {
                    lastPersist[0] = now;
                    try {
                        PlayerRepository.setField(getUuid(), "skyblock.god_potion_expires", newExpiry);
                    } catch (Exception ignored) {}
                }
                return TaskSchedule.seconds(1);
            }
            if (now >= expiry) {
                removeEffect(effectId);
                return TaskSchedule.stop();
            }
            return TaskSchedule.seconds(1);
        }, ExecutionType.TICK_END);
        effectTasks.put(effectId, task);
    }

    /**
     * True inside The Catacombs: either the dedicated DUNGEON server role
     * ({@code ASCENT_SERVER_TYPE=DUNGEON}) or a {@code dungeon_*} world instance.
     * Dungeon Hub ({@code DUNGEON_HUB} / world {@code dungeon_hub}) is excluded.
     */
    public boolean isInDungeon() {
        String serverType = System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB");
        if (serverType.equalsIgnoreCase("DUNGEON")) return true;
        var instance = getInstance();
        if (instance == null) return false;
        String worldId = instance.getTag(WorldHandler.worldID);
        return worldId != null && worldId.startsWith("dungeon_") && !worldId.equals("dungeon_hub");
    }

    /** True on a Private Island server/world: God Potion stays active but its timer is frozen. */
    public boolean isInPrivateIsland() {
        String serverType = System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB");
        if (serverType.equalsIgnoreCase("ISLAND")) return true;
        var instance = getInstance();
        if (instance == null) return false;
        String worldId = instance.getTag(WorldHandler.worldID);
        return worldId != null && (worldId.equals("island") || worldId.startsWith("island_") || worldId.startsWith("private_island"));
    }

    /** True in the Dungeon Hub lobby world (God Potion must stay active there). */
    public boolean isInDungeonHub() {
        String serverType = System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB");
        if (serverType.equalsIgnoreCase("DUNGEON_HUB")) return true;
        var instance = getInstance();
        if (instance == null) return false;
        return "dungeon_hub".equals(instance.getTag(WorldHandler.worldID));
    }

    /**
     * Dungeon pause flag usable by the dungeon agent. DungeonInstance can call
     * {@link #setDungeonPaused(boolean)} / {@link #refreshForDungeon()} when a
     * player enters or leaves a floor.
     */
    public boolean isDungeonPaused() {
        return dungeonPausedOverride || isInDungeon();
    }

    public void setDungeonPaused(boolean paused) {
        this.dungeonPausedOverride = paused;
        refreshForDungeon();
    }

    /** Re-evaluates God Potion suspension, vanilla effects, stats and ActionBar. */
    public void refreshForDungeon() {
        syncGodPotionVanillaPause(isDungeonPaused());
        updatePlayer();
    }

    public boolean isEtherwarpDisabled() {
        return etherwarpDisabled;
    }

    public void setEtherwarpDisabled(boolean disabled) {
        this.etherwarpDisabled = disabled;
    }

    public boolean isGodPotionActive() {
        return statEffects.containsKey("god_potion");
    }

    /** God Potion is owned but temporarily disabled/paused inside The Catacombs. */
    public boolean isGodPotionSuspended() {
        return isGodPotionActive() && isDungeonPaused();
    }

    public long getGodPotionRemainingSeconds() {
        if (!isGodPotionActive()) return 0L;
        long expiry = effectExpiries.getOrDefault("god_potion", 0L);
        return Math.max(0L, (expiry - System.currentTimeMillis()) / 1000L);
    }

    private static net.minestom.server.potion.PotionEffect potionEffect(String key) {
        net.minestom.server.potion.PotionEffect effect =
                net.minestom.server.potion.PotionEffect.fromKey("minecraft:" + key);
        if (effect == null) effect = net.minestom.server.potion.PotionEffect.fromKey(key);
        return effect;
    }

    private void applyGodPotionVanillaEffects(int durationSeconds) {
        int ticks = Math.max(20, Math.min(durationSeconds, 192 * 60 * 60) * 20);
        for (int i = 0; i < GOD_POTION_VANILLA_KEYS.length; i++) {
            addPotionEffect(GOD_POTION_VANILLA_KEYS[i], ticks, GOD_POTION_VANILLA_AMPS[i]);
        }
        godPotionVanillaApplied = true;
    }

    private void clearGodPotionVanillaEffects() {
        if (!godPotionVanillaApplied) return;
        for (String key : GOD_POTION_VANILLA_KEYS) {
            var effect = potionEffect(key);
            if (effect != null) {
                try {
                    removeEffect(effect);
                } catch (Exception ignored) {}
            }
        }
        godPotionVanillaApplied = false;
    }

    /** Removes vanilla God Potion effects inside The Catacombs and re-applies them on leave. */
    private void syncGodPotionVanillaPause(boolean paused) {
        if (!statEffects.containsKey("god_potion")) {
            if (godPotionVanillaApplied) clearGodPotionVanillaEffects();
            return;
        }
        long expiry = effectExpiries.getOrDefault("god_potion", 0L);
        long remainingMs = expiry - System.currentTimeMillis();
        if (remainingMs <= 0) {
            if (godPotionVanillaApplied) clearGodPotionVanillaEffects();
            return;
        }
        if (paused) {
            if (godPotionVanillaApplied) clearGodPotionVanillaEffects();
        } else if (!godPotionVanillaApplied) {
            int remainingSeconds = (int) Math.max(1L, (remainingMs + 999L) / 1000L);
            applyGodPotionVanillaEffects(remainingSeconds);
        }
    }

    private void addPotionEffect(String key, int durationTicks, int amplifier) {
        var effect = potionEffect(key);
        if (effect == null) return;
        // Minestom Potion constructor is (effect, amplifier, durationTicks).
        addEffect(new net.minestom.server.potion.Potion(effect, amplifier, durationTicks));
    }

    /** Re-applies God Potion stat/vanilla effects after switching servers or relogging. */
    public void restorePersistedEffects() {
        try {
            long expiry = PlayerRepository.getField(getUuid(), "skyblock.god_potion_expires", 0L);
            if (expiry <= 0) return;
            long remainingMs = expiry - System.currentTimeMillis();
            if (remainingMs <= 0) {
                PlayerRepository.removeField(getUuid(), "skyblock.god_potion_expires");
                return;
            }
            if (statEffects.containsKey("god_potion")) return;
            int seconds = (int) Math.max(1, remainingMs / 1000L);
            // Keep the original expiry instead of extending it.
            applyEffect("god_potion", fun.ascent.skyblock.item.items.consumables.GodPotion.getBonuses(), seconds);
            long newExpiry = System.currentTimeMillis() + seconds * 1000L;
            effectExpiries.put("god_potion", expiry);
            PlayerRepository.setField(getUuid(), "skyblock.god_potion_expires", expiry);
        } catch (Exception e) {
            LOGGER.warn("Failed to restore persisted God Potion effects for {}", getUuid(), e);
        }
    }

    public Map<String, Map<Stats, Double>> getActiveStatEffects() {
        return Collections.unmodifiableMap(statEffects);
    }

    public Map<String, Long> getEffectExpiries() {
        return Collections.unmodifiableMap(effectExpiries);
    }

    public boolean startCooldown(String key, int seconds) {
        long now = System.currentTimeMillis();
        Long expires = abilityCooldowns.get(key);
        if (expires != null && now < expires) return false;
        abilityCooldowns.put(key, now + seconds * 1000L);
        return true;
    }

    public int getCooldownRemaining(String key) {
        Long expires = abilityCooldowns.get(key);
        if (expires == null) return 0;
        return Math.max(0, (int) Math.ceil((expires - System.currentTimeMillis()) / 1000.0));
    }

    public double playerStat(Stats stat) {
        return stat.applyCap(calculateRawStat(stat));
    }

    @Nullable
    public PlayerSkillData getSkillData() {
        return activeProfileData != null ? activeProfileData.skillData : null;
    }

    public ProfilePlayer getPlayerProfile(SkyblockProfile profile) {
        for (ProfilePlayer pp : profile.profilePlayers) {
            if (pp.playerUUID.equals(getUuid())) return pp;
        }
        return null;
    }

    public void setCoins(double coins) { if (activeProfileData != null) activeProfileData.playerCoins = coins; }
    public double getCoins() { return activeProfileData != null ? activeProfileData.playerCoins : 0; }
    public void setBits(double bits) { if (activeProfileData != null) activeProfileData.playerBits = bits; }
    public double getBits() { return activeProfileData != null ? activeProfileData.playerBits : 0; }
    public void setGold(double gold) { if (activeProfileData != null) activeProfileData.playerGold = gold; }
    public double getGold() { return activeProfileData != null ? activeProfileData.playerGold : 0; }
    public void setSkyblockLevel(SkyblockLevel level) { if (activeProfileData != null) activeProfileData.level = level; }
    public SkyblockLevel getSkyblockLevel() { return activeProfileData != null ? activeProfileData.level : null; }
    public void setSkyblockHotmData(HotmData data) { if (activeProfileData != null) activeProfileData.hotmData = data; }
    public HotmData getSkyblockHotmData() { return activeProfileData != null ? activeProfileData.hotmData : null; }

    // ─── Drop Alert Toggle ───────────────────────────────────────────
    private static final Tag<Boolean> DROP_ALERTS_DISABLED = Tag.Boolean("drop_alerts_disabled").defaultValue(false);

    public boolean hasDropAlertsDisabled() {
        Boolean val = getTag(DROP_ALERTS_DISABLED);
        return val != null && val;
    }

    public void setDropAlertsDisabled(boolean disabled) {
        setTag(DROP_ALERTS_DISABLED, disabled);
    }

    // ─── Coins Helper ────────────────────────────────────────────────
    public void addCoins(double amount) {
        if (activeProfileData != null) {
            activeProfileData.playerCoins += amount;
        }
    }

    public void removeCoins(double amount) {
        if (activeProfileData != null) {
            activeProfileData.playerCoins = Math.max(0, activeProfileData.playerCoins - amount);
        }
    }
}
