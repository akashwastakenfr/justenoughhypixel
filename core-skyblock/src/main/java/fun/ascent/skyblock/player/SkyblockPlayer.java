package fun.ascent.skyblock.player;

import fun.ascent.database.PlayerRepository;
import fun.ascent.skyblock.enchantment.EnchantmentNBT;
import fun.ascent.skyblock.enchantment.EnchantmentRegistry;
import fun.ascent.skyblock.hotm.HotmData;
import fun.ascent.skyblock.player.actionbar.ActionBar;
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
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import net.kyori.adventure.sound.Sound;

import java.util.*;
import fun.ascent.skyblock.item.SkyblockItem;
import net.minestom.server.coordinate.Pos;

@Getter
public class SkyblockPlayer extends Player {

    private final Map<UUID, SkyblockProfile> playerProfiles = new HashMap<>();
    private SkyblockProfile activeProfile;
    private ProfilePlayer activeProfileData;

    private double currentHealth;
    private double currentMana;
    private final PlayerShopData shoppingData = new PlayerShopData();

    private final Map<String, Map<Stats, Double>> statEffects = new HashMap<>();
    private final Map<String, Long> effectExpiries = new HashMap<>();
    private final Map<String, Task> effectTasks = new HashMap<>();
    private final Map<String, Long> abilityCooldowns = new HashMap<>();

    public static final Tag<UUID> sbProfileID = Tag.UUID("profile_id");
    public static final Tag<Boolean> FIRST_TIME_JOIN_TAG = Tag.Boolean("first_time_join").defaultValue(false);

    public SkyblockPlayer(PlayerConnection playerConnection, GameProfile gameProfile) {
        super(playerConnection, gameProfile);
        this.currentHealth = Stats.HEALTH.getBaseStat();
        this.currentMana = Stats.INTELLIGENCE.getBaseStat();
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
        return false;
    }

    public void loadProfiles() {
        ProfileManager.loadProfilesForPlayer(this);
        String lastProfileId = PlayerRepository.getField(getUuid(), "skyblock.last_profile_id", null);
        if (lastProfileId != null) {
            setActiveProfile(UUID.fromString(lastProfileId));
        } else if (!playerProfiles.isEmpty()) {
            setActiveProfile(playerProfiles.keySet().iterator().next());
        }
    }

    public void addProfile(SkyblockProfile profile) {
        System.out.println(profile.profileName + " : " + profile.profileID);
        playerProfiles.put(profile.profileID, profile);
    }

    public void setActiveProfile(UUID profileID) {
        System.out.println(playerProfiles.size());
        SkyblockProfile target = playerProfiles.get(profileID);
        if (target == null) return;
        this.activeProfile = target;
        System.out.println("UUID to Match: " + this.getUuid());
        for (ProfilePlayer pp : target.profilePlayers) {
            if (pp.playerUUID.equals(getUuid())) {
                this.activeProfileData = pp;
                this.activeProfileData.skyblockPlayer = this;

                getInventory().clear();
                setEquipment(EquipmentSlot.BOOTS, ItemStack.AIR);
                setEquipment(EquipmentSlot.LEGGINGS, ItemStack.AIR);
                setEquipment(EquipmentSlot.CHESTPLATE, ItemStack.AIR);
                setEquipment(EquipmentSlot.HELMET, ItemStack.AIR);
                setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.AIR);
                setEquipment(EquipmentSlot.OFF_HAND, ItemStack.AIR);

                pp.getDataHandler().syncToPlayer(this);

                System.out.println("Profile Set Correctly");
                updatePlayer();
                this.currentHealth = maxStat(Stats.HEALTH);
                this.currentMana = maxStat(Stats.INTELLIGENCE);
                break;
            }
            System.out.println("Not Right UUID: " + pp.playerUUID);
        }
        setTag(sbProfileID, this.activeProfile.profileID);
        PlayerRepository.setField(getUuid(), "skyblock.last_profile_id", profileID.toString());
        this.activeProfile.claimInterest(this);
    }

    public void updatePlayer() {
        if (this.activeProfile == null) return;
        this.activeProfileData.updateStats();
        this.currentHealth = Math.min(currentHealth, maxStat(Stats.HEALTH));
        this.currentMana = Math.min(currentMana, maxStat(Stats.INTELLIGENCE));
    }

    public void addHealth(double amount) {
        currentHealth = Math.min(currentHealth + amount, maxStat(Stats.HEALTH));
    }

    public boolean removeHealth(double amount) {
        currentHealth = Math.max(0, currentHealth - amount);
        if (currentHealth <= 0) {
            kill();
            return true;
        }
        return false;
    }

    @Override
    public void kill() {
        this.currentHealth = maxStat(Stats.HEALTH);
        this.currentMana = maxStat(Stats.INTELLIGENCE);

        Pos respawnPos = getRespawnPoint();

        teleport(respawnPos);
        triggerStatus((byte) 2);

        playSound(Sound.sound(Key.key("entity.player.death"), Sound.Source.PLAYER, 1.0f, 1.0f), Sound.Emitter.self());

        sendMessage("§c☠ §7You died!");

        if (activeProfileData != null) {
            boolean hasActiveCookie = activeProfileData.boosterCookieExpires > System.currentTimeMillis();
            if (!hasActiveCookie) {
                double coins = activeProfileData.playerCoins;
                if (coins > 0) {
                    double lost = coins / 2.0;
                    removeCoins(lost);
                    sendMessage("§cYou died and lost " + String.format("%,.1f", lost) + " coins!");
                }
            } else {
                sendMessage("§aSaved by Booster Cookie! Kept all your coins!");
            }
        }
    }

    public void addMana(double amount) {
        currentMana = Math.min(currentMana + amount, maxStat(Stats.INTELLIGENCE));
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
        if (activeProfileData == null) return stat.getBaseStat();
        Stat entry = activeProfileData.stats.get(stat.name().toLowerCase());
        double base = entry != null ? entry.getCurValue() : stat.getBaseStat();
        double bonus = statEffects.values().stream()
                .mapToDouble(bonuses -> bonuses.getOrDefault(stat, 0.0))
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
                    bonus += growthLevel * 15.0;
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
                if (stat == Stats.INTELLIGENCE && slot == EquipmentSlot.HELMET) {
                    bonus += EnchantmentNBT.getEnchantmentLevel(
                            armorPiece, EnchantmentRegistry.BIG_BRAIN) * 5.0;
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
            applyGodPotionVanillaEffects(durationSeconds);
            try {
                PlayerRepository.setField(getUuid(), "skyblock.god_potion_expires", expiry);
            } catch (Exception ignored) {}
        }
        updatePlayer();
        Task task = MinecraftServer.getSchedulerManager()
                .buildTask(() -> {
                    statEffects.remove(effectId);
                    effectExpiries.remove(effectId);
                    effectTasks.remove(effectId);
                    if ("god_potion".equals(effectId)) {
                        try {
                            PlayerRepository.removeField(getUuid(), "skyblock.god_potion_expires");
                        } catch (Exception ignored) {}
                    }
                    updatePlayer();
                })
                .delay(TaskSchedule.seconds(durationSeconds))
                .schedule();
        effectTasks.put(effectId, task);
    }

    private static net.minestom.server.potion.PotionEffect potionEffect(String key) {
        net.minestom.server.potion.PotionEffect effect =
                net.minestom.server.potion.PotionEffect.fromKey("minecraft:" + key);
        if (effect == null) effect = net.minestom.server.potion.PotionEffect.fromKey(key);
        return effect;
    }

    private void applyGodPotionVanillaEffects(int durationSeconds) {
        int ticks = Math.max(20, Math.min(durationSeconds, 24 * 60 * 60) * 20);
        addPotionEffect("jump_boost", ticks, 2);
        addPotionEffect("night_vision", ticks, 0);
        addPotionEffect("fire_resistance", ticks, 0);
        addPotionEffect("water_breathing", ticks, 0);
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
        } catch (Exception ignored) {}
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
