package fun.ascent.skyblock.pets;

import fun.ascent.database.PlayerRepository;
import fun.ascent.skyblock.events.EventManager;
import fun.ascent.skyblock.events.PlayerKillMobEvent;
import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.skill.SkillRegistry;
import fun.ascent.skyblock.player.skill.SkillType;
import fun.ascent.skyblock.player.skill.event.SkillXpGainEvent;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.timer.ExecutionType;
import net.minestom.server.timer.TaskSchedule;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToDoubleFunction;

import static fun.ascent.common.StringUtility.text;

/**
 * Runtime for the pets system: persistence, active-pet stat effects, XP gain, Pet Score
 * Magic Find and the periodic refresh that keeps conditional perks in sync with live stats.
 *
 * <p>Hooks:</p>
 * <ul>
 *   <li>{@link #onJoin(SkyblockPlayer)} — called from PlayerJoinPostEvent; restores the
 *       persisted active pet ({@code skyblock.active_pet}) and its stat effect.</li>
 *   <li>{@code SkillXpGainEvent} — active pet gains XP from skill XP (full rate for its
 *       attributed skill, 25% otherwise, scaled by Taming Wisdom) and grants Taming XP.</li>
 *   <li>{@link PlayerKillMobEvent} — Golden Dragon Symbiosis coin bonus.</li>
 *   <li>{@code PlayerDisconnectEvent} — flushes dirty pet data.</li>
 * </ul>
 */
public final class PetManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(PetManager.class);

    /** ~10 years; pet effects are permanent until despawned/replaced. */
    public static final int EFFECT_SECONDS = 315_360_000;
    /** Pet Score Magic Find effect id. */
    public static final String SCORE_EFFECT_ID = "pet_score";
    /** XP granted by one click on the Pet Training helper item in the Pets menu. */
    public static final double TRAINING_XP = 250_000.0;
    /** Fraction of pet XP converted into Taming skill XP (1 Taming XP per 4 Pet XP). */
    public static final double TAMING_XP_PER_PET_XP = 0.25;
    /** Pet XP multiplier when the skill that granted XP does not match the pet's attributed skill. */
    public static final double OFF_SKILL_PET_XP_MULTIPLIER = 0.25;

    private static final String FIELD_PETS = "skyblock.pets";
    private static final String FIELD_ACTIVE = "skyblock.active_pet";

    private static final Map<UUID, PetPlayerData> CACHE = new ConcurrentHashMap<>();
    private static final Object LOAD_LOCK = new Object();
    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);
    private static final AtomicInteger TICK_COUNTER = new AtomicInteger();

    private PetManager() {
    }

    // ------------------------------------------------------------------
    // Lifecycle / registration
    // ------------------------------------------------------------------

    /** Called from PlayerJoinPostEvent for every spawned SkyblockPlayer. */
    public static void onJoin(SkyblockPlayer player) {
        if (player == null) return;
        ensureInitialized();
        PetPlayerData data = getData(player);
        applyActivePet(player, data);
    }

    /** Registers listeners and the 1-second conditional stat refresh task (idempotent). */
    public static void ensureInitialized() {
        if (!INITIALIZED.compareAndSet(false, true)) return;

        try {
            EventManager.registerEvent(new SEvent<SkillXpGainEvent>() {
                @Override
                public void onEvent(SkillXpGainEvent event) {
                    handleSkillXp(event);
                }
            });
        } catch (Exception e) {
            LOGGER.warn("[Pets] Failed to register SkillXpGainEvent listener: {}", e.toString());
        }

        try {
            EventManager.registerEvent(new SEvent<PlayerDisconnectEvent>() {
                @Override
                public void onEvent(PlayerDisconnectEvent event) {
                    handleDisconnect(event.getPlayer());
                }
            });
        } catch (Exception e) {
            LOGGER.warn("[Pets] Failed to register PlayerDisconnectEvent listener: {}", e.toString());
        }

        try {
            EventManager.handler.addListener(PlayerKillMobEvent.class, PetManager::handleKillMob);
        } catch (Exception e) {
            LOGGER.warn("[Pets] Failed to register PlayerKillMobEvent listener: {}", e.toString());
        }

        try {
            startTicker();
        } catch (Exception e) {
            LOGGER.warn("[Pets] Failed to start pet refresh task: {}", e.toString());
        }
    }

    private static void startTicker() {
        MinecraftServer.getSchedulerManager().submitTask(() -> {
            int tick = TICK_COUNTER.incrementAndGet();
            boolean flushDirty = tick % 10 == 0;
            for (Player online : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                if (!(online instanceof SkyblockPlayer player)) continue;
                UUID uuid = player.getUuid();
                try {
                    if (!CACHE.containsKey(uuid)) continue;
                    refreshActivePet(player);
                    if (flushDirty) {
                        PetPlayerData data = CACHE.get(uuid);
                        if (data != null && data.isDirty()) save(uuid, data);
                    }
                } catch (Exception ignored) {
                    // Never let one player's refresh break the shared ticker.
                }
            }
            return TaskSchedule.tick(20);
        }, ExecutionType.TICK_END);
    }

    // ------------------------------------------------------------------
    // Data access / persistence
    // ------------------------------------------------------------------

    public static PetPlayerData getData(SkyblockPlayer player) {
        UUID uuid = player.getUuid();
        PetPlayerData cached = CACHE.get(uuid);
        if (cached != null) return cached;
        synchronized (LOAD_LOCK) {
            cached = CACHE.get(uuid);
            if (cached != null) return cached;
            PetPlayerData loaded = load(uuid);
            CACHE.put(uuid, loaded);
            refreshPetScoreEffect(player, loaded);
            return loaded;
        }
    }

    public static boolean isActive(SkyblockPlayer player, OwnedPet pet) {
        if (player == null || pet == null) return false;
        PetPlayerData data = CACHE.get(player.getUuid());
        return data != null && pet.key().equals(data.getActiveKey());
    }

    public static OwnedPet getActivePet(SkyblockPlayer player) {
        if (player == null) return null;
        return getData(player).getActivePet();
    }

    private static PetPlayerData load(UUID uuid) {
        PetPlayerData data = new PetPlayerData(uuid);
        boolean loadedAny = false;
        try {
            Document doc = PlayerRepository.getField(uuid, FIELD_PETS, null);
            if (doc != null) {
                for (String key : doc.keySet()) {
                    Object raw = doc.get(key);
                    if (!(raw instanceof Document petDoc)) continue;
                    try {
                        String typeName = petDoc.getString("type");
                        String rarityName = petDoc.getString("rarity");
                        if (typeName == null || rarityName == null) {
                            int split = key.indexOf(':');
                            if (split <= 0) continue;
                            typeName = key.substring(0, split);
                            rarityName = key.substring(split + 1);
                        }
                        PetType type = PetType.valueOf(typeName);
                        Rarity rarity = Rarity.valueOf(rarityName);
                        if (!type.supports(rarity)) continue;
                        Object xpRaw = petDoc.get("xp");
                        double xp = xpRaw instanceof Number n ? n.doubleValue() : 0.0;
                        data.put(new OwnedPet(type, rarity, xp));
                        loadedAny = true;
                    } catch (Exception ignored) {
                        // Skip malformed pet entries, keep the rest.
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("[Pets] Failed to load pets for {}: {}", uuid, e.toString());
        }

        if (loadedAny) {
            try {
                String active = PlayerRepository.getField(uuid, FIELD_ACTIVE, null);
                if (active != null && data.owns(active)) {
                    data.setActiveKey(active);
                }
            } catch (Exception ignored) {
            }
        } else {
            // First join (or no saved pets yet): grant the showcase starter collection.
            grantStarterPets(data);
            try {
                save(uuid, data);
            } catch (Exception e) {
                LOGGER.warn("[Pets] Failed to persist starter pets for {}: {}", uuid, e.toString());
            }
        }
        return data;
    }

    /** Persists the pet collection and active pet selection into PlayerRepository. */
    public static void save(UUID uuid, PetPlayerData data) {
        if (uuid == null || data == null) return;
        Document petsDoc = new Document();
        for (OwnedPet pet : data.allPets()) {
            Document petDoc = new Document();
            petDoc.put("type", pet.getType().name());
            petDoc.put("rarity", pet.getRarity().name());
            petDoc.put("xp", pet.getXp());
            petsDoc.put(pet.key(), petDoc);
        }
        data.clearDirty();
        PlayerRepository.setField(uuid, FIELD_PETS, petsDoc);
        String activeKey = data.getActiveKey();
        if (activeKey != null && data.owns(activeKey)) {
            PlayerRepository.setField(uuid, FIELD_ACTIVE, activeKey);
        } else {
            PlayerRepository.removeField(uuid, FIELD_ACTIVE);
        }
    }

    private static void persistQuietly(UUID uuid, PetPlayerData data) {
        try {
            save(uuid, data);
        } catch (Exception e) {
            LOGGER.warn("[Pets] Failed to save pets for {}: {}", uuid, e.toString());
        }
    }

    /**
     * Starter showcase pets granted the first time a player opens/joins with no saved pet data:
     * 5 Legendary pets covering maxed, mid-level and freshly hatched states. Active pet starts empty.
     */
    private static void grantStarterPets(PetPlayerData data) {
        addStarter(data, PetType.ENDER_DRAGON, Rarity.LEGENDARY, 100);
        addStarter(data, PetType.GOLDEN_DRAGON, Rarity.LEGENDARY, 101);
        addStarter(data, PetType.BABY_YETI, Rarity.LEGENDARY, 65);
        addStarter(data, PetType.WOLF, Rarity.LEGENDARY, 60);
        addStarter(data, PetType.TIGER, Rarity.LEGENDARY, 100);
        addStarter(data, PetType.ELEPHANT, Rarity.LEGENDARY, 70);
        data.setActiveKey(null);
    }

    private static void addStarter(PetPlayerData data, PetType type, Rarity rarity, int level) {
        double xp = PetXpTable.totalXpForLevel(type, rarity, level);
        data.put(new OwnedPet(type, rarity, xp));
    }

    // ------------------------------------------------------------------
    // Active pet & stat effects
    // ------------------------------------------------------------------

    public static String effectId(PetType type) {
        return "pet_" + type.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Summons/despawns a pet. Recomputes and reapplies stat effects and persists the
     * active pet field. Returns true when the pet is now active, false when despawned
     * (or the key is not owned).
     */
    public static boolean toggleActive(SkyblockPlayer player, String key) {
        if (player == null || key == null) return false;
        PetPlayerData data = getData(player);
        OwnedPet pet = data.get(key);
        if (pet == null) return false;
        boolean nowActive;
        if (key.equals(data.getActiveKey())) {
            data.setActiveKey(null);
            nowActive = false;
        } else {
            data.setActiveKey(key);
            nowActive = true;
        }
        persistQuietly(player.getUuid(), data);
        applyActivePet(player, data);
        return nowActive;
    }

    /** Clears every pet stat effect previously applied via {@link #effectId(PetType)}. */
    private static boolean clearPetEffects(SkyblockPlayer player) {
        boolean clearedAny = false;
        for (PetType type : PetType.values()) {
            String id = effectId(type);
            if (player.getActiveStatEffects().containsKey(id)) {
                player.clearEffect(id);
                clearedAny = true;
            }
        }
        return clearedAny;
    }

    /**
     * Rebuilds the active pet's stat effect from scratch (used on summon/despawn, level-up
     * and join restore). Raw stats are read with all pet effects cleared first so
     * multiplicative perks are computed from non-pet totals.
     */
    public static void applyActivePet(SkyblockPlayer player, PetPlayerData data) {
        if (player == null || data == null) return;
        boolean clearedAny = clearPetEffects(player);
        OwnedPet active = data.getActivePet();
        if (active == null) {
            if (!clearedAny) player.updatePlayer();
            return;
        }
        Map<Stats, Double> bonuses = PetBonuses.compute(player, active,
                stat -> Math.max(0.0, player.playerStat(stat)));
        if (bonuses.isEmpty()) {
            // Dormant Golden Dragon Egg has no stats: no effect entry, just refresh bars.
            player.updatePlayer();
            return;
        }
        player.applyEffect(effectId(active.getType()), bonuses, EFFECT_SECONDS);
    }

    /**
     * Periodic conditional-perk refresh (every second). Recomputes the active pet bonus
     * with its own current effect subtracted from live stats, and only re-applies the
     * effect when something changed (held AOTD, nearby wolves, Magic Find, bank, gear...).
     */
    public static void refreshActivePet(SkyblockPlayer player) {
        if (player == null) return;
        PetPlayerData data = CACHE.get(player.getUuid());
        if (data == null) return;
        OwnedPet active = data.getActivePet();
        if (active == null) return;
        String id = effectId(active.getType());
        Map<Stats, Double> current = player.getActiveStatEffects().get(id);
        if (current == null) {
            Map<Stats, Double> fresh = PetBonuses.compute(player, active,
                    stat -> Math.max(0.0, player.playerStat(stat)));
            if (!fresh.isEmpty()) player.applyEffect(id, fresh, EFFECT_SECONDS);
            return;
        }
        Map<Stats, Double> snapshot = new EnumMap<>(Stats.class);
        snapshot.putAll(current);
        ToDoubleFunction<Stats> rawWithoutPet = stat ->
                Math.max(0.0, player.playerStat(stat) - snapshot.getOrDefault(stat, 0.0));
        Map<Stats, Double> fresh = PetBonuses.compute(player, active, rawWithoutPet);
        if (fresh.isEmpty()) {
            player.clearEffect(id);
        } else if (!snapshot.equals(fresh)) {
            player.applyEffect(id, fresh, EFFECT_SECONDS);
        }
    }

    /** Applies/updates the Pet Score Magic Find effect (kept separate from the active pet effect). */
    public static void refreshPetScoreEffect(SkyblockPlayer player, PetPlayerData data) {
        if (player == null || data == null) return;
        int magicFind = PetScore.magicFindFor(data.allPets());
        Map<Stats, Double> current = player.getActiveStatEffects().get(SCORE_EFFECT_ID);
        if (magicFind <= 0) {
            if (current != null) player.clearEffect(SCORE_EFFECT_ID);
            return;
        }
        Map<Stats, Double> bonus = Map.of(Stats.MAGIC_FIND, (double) magicFind);
        if (current != null && current.equals(bonus)) return;
        player.applyEffect(SCORE_EFFECT_ID, bonus, EFFECT_SECONDS);
    }

    // ------------------------------------------------------------------
    // XP, training, level-ups
    // ------------------------------------------------------------------

    /**
     * Grants TRAINING_XP to the active pet (Pets menu helper). Returns false when there is
     * no active pet or it is already at max level.
     */
    public static boolean trainActive(SkyblockPlayer player, double amount) {
        if (player == null || amount <= 0) return false;
        PetPlayerData data = getData(player);
        OwnedPet active = data.getActivePet();
        if (active == null || active.isMaxLevel()) return false;
        addPetXp(player, data, active, amount);
        persistQuietly(player.getUuid(), data);
        return true;
    }

    private static void addPetXp(SkyblockPlayer player, PetPlayerData data, OwnedPet pet, double amount) {
        if (pet == null || amount <= 0 || Double.isNaN(amount)) return;
        int oldLevel = pet.getLevel();
        pet.addXp(amount);
        int newLevel = pet.getLevel();
        data.markDirty();
        if (newLevel > oldLevel) {
            handlePetLevelUp(player, data, pet, oldLevel, newLevel);
        }
    }

    private static void handlePetLevelUp(SkyblockPlayer player, PetPlayerData data, OwnedPet pet,
                                          int oldLevel, int newLevel) {
        boolean hatchedNow = pet.getType() == PetType.GOLDEN_DRAGON
                && oldLevel < PetType.GOLDEN_DRAGON_HATCH_LEVEL
                && newLevel >= PetType.GOLDEN_DRAGON_HATCH_LEVEL;
        if (player != null) {
            if (hatchedNow) {
                player.sendMessage(text("<gray>Your <gold>Golden Dragon Egg <gray>hatched into a "
                        + pet.getRarity().getColor() + "Golden Dragon Pet <gray>at <aqua>Level " + newLevel + "<gray>!"));
            } else {
                String subject = pet.isEgg()
                        ? "<gold>Golden Dragon Egg"
                        : pet.getRarity().getColor() + pet.getType().getDisplayName() + " Pet";
                player.sendMessage(text("<gray>Your " + subject + " <gray>leveled up to <aqua>Level " + newLevel + "<gray>!"));
            }
            player.playSound(Sound.sound(Key.key("entity.player.levelup"), Sound.Source.PLAYER, 0.6f, 1.5f),
                    Sound.Emitter.self());
        }

        if (newLevel >= pet.getType().getMaxLevel()) {
            // Reaching max level adds +1 Pet Score, which can unlock another Magic Find threshold.
            refreshPetScoreEffect(player, data);
        }
        if (player != null && pet.key().equals(data.getActiveKey())) {
            applyActivePet(player, data);
            persistQuietly(player.getUuid(), data);
        }
    }

    private static void handleSkillXp(SkillXpGainEvent event) {
        if (event == null) return;
        // Taming XP is generated by pet XP itself; never feed it back into pet XP.
        if (event.skillType() == SkillType.TAMING) return;
        SkyblockPlayer player = event.player();
        if (player == null || event.xpGained() <= 0) return;
        PetPlayerData data = CACHE.get(player.getUuid());
        if (data == null) return;
        OwnedPet active = data.getActivePet();
        if (active == null) return;

        boolean matching = PetBonuses.matchesSkill(active.getType().getSkillType(), event.skillType());
        double multiplier = matching ? 1.0 : OFF_SKILL_PET_XP_MULTIPLIER;
        double tamingWisdom = Math.max(0.0, player.playerStat(Stats.TAMING_WISDOM));
        double petXp = event.xpGained() * (1.0 + tamingWisdom / 100.0) * multiplier;
        if (petXp <= 0) return;

        addPetXp(player, data, active, petXp);

        double tamingXp = petXp * TAMING_XP_PER_PET_XP;
        if (tamingXp > 0) {
            try {
                SkillRegistry.grantXp(player, SkillType.TAMING, tamingXp);
            } catch (Exception ignored) {
                // Taming skill may be unavailable in isolated tests; pet XP above still applied.
            }
        }
    }

    // ------------------------------------------------------------------
    // Other listeners
    // ------------------------------------------------------------------

    private static void handleKillMob(PlayerKillMobEvent event) {
        if (event == null || event.getPlayer() == null) return;
        SkyblockPlayer player = event.getPlayer();
        PetPlayerData data = CACHE.get(player.getUuid());
        if (data == null) return;
        OwnedPet dragon = data.get(PetType.GOLDEN_DRAGON, Rarity.LEGENDARY);
        if (dragon == null || dragon.getLevel() < 200) return;
        int companions = 0;
        for (OwnedPet pet : data.allPets()) {
            if (pet.getType() == PetType.GOLDEN_DRAGON) continue;
            if (pet.getType().getSkillType() == SkillType.COMBAT && pet.isMaxLevel()) companions++;
        }
        if (companions > 0) {
            player.addCoins(5.0 * companions);
        }
    }

    private static void handleDisconnect(Player player) {
        if (player == null) return;
        UUID uuid = player.getUuid();
        PetPlayerData data = CACHE.remove(uuid);
        if (data != null) {
            try {
                save(uuid, data);
            } catch (Exception e) {
                LOGGER.warn("[Pets] Failed to save pets on disconnect for {}: {}", uuid, e.toString());
            }
        }
    }
}
