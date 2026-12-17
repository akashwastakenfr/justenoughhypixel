package fun.ascent.skyblock.player.profiles;

import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.MinecraftServer;
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class ProfileManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProfileManager.class);

    public static final Map<UUID, SkyblockProfile> profiles = new ConcurrentHashMap<>();

    private static final Set<UUID> dirtyProfiles = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<UUID, Long> lastSavedAt = new ConcurrentHashMap<>();

    private static volatile long autoSaveIntervalMs =
            Math.max(0L, Long.getLong("ascent.profile.autosave.ms", 30_000L));

    private static volatile boolean autoSaveStarted;
    private static volatile Task autoSaveTask;
    private static ScheduledExecutorService fallbackExecutor;
    private static ScheduledFuture<?> fallbackFuture;

    public static SkyblockProfile getProfile(UUID tag) {
        if (tag == null) return null;
        return profiles.get(tag);
    }

    public static ProfilePlayer getPlayerProfile(SkyblockPlayer player) {
        if (player == null) return null;
        if (player.getActiveProfileData() != null) return player.getActiveProfileData();
        SkyblockProfile profile = getProfile(player.getTag(SkyblockPlayer.sbProfileID));
        if (profile == null) return null;
        return player.getPlayerProfile(profile);
    }

    public static SkyblockProfile createProfile(SkyblockPlayer player) {
        SkyblockProfile profile = new SkyblockProfile(player != null ? List.of(player) : List.of());
        profile.generateIsland();
        register(profile);
        if (player != null) {
            player.setActiveProfile(profile.profileID);
        }
        boolean saved = ProfileStore.saveProfile(profile);
        if (saved) markSaved(profile.profileID);
        LOGGER.info("Created profile '{}' ({}) for {} (saved={})",
                profile.profileName, profile.profileID, player != null ? player.getUuid() : "none", saved);
        return profile;
    }

    /** Immediate durable save (used on disconnect, transfers, /bank, shutdown). */
    public static void saveProfile(UUID profileID) {
        flushProfile(profileID);
    }

    /** Immediate save returning whether the profile was persisted. */
    public static boolean flushProfile(UUID profileID) {
        if (profileID == null) return false;
        SkyblockProfile profile = profiles.get(profileID);
        if (profile == null) {
            LOGGER.debug("Save requested for profile {} which is not loaded in this server", profileID);
            return false;
        }
        boolean ok = ProfileStore.saveProfile(profile);
        if (ok) markSaved(profileID);
        return ok;
    }

    private static void markSaved(UUID profileID) {
        if (profileID == null) return;
        lastSavedAt.put(profileID, System.currentTimeMillis());
        dirtyProfiles.remove(profileID);
    }

    /** Marks a loaded profile as changed for the next throttled auto-save tick. */
    public static void markDirty(UUID profileID) {
        if (profileID == null) return;
        if (profiles.containsKey(profileID)) {
            dirtyProfiles.add(profileID);
        } else {
            LOGGER.debug("Ignoring markDirty for unloaded profile {}", profileID);
        }
    }

    public static void loadProfilesForPlayer(SkyblockPlayer player) {
        if (player == null) return;
        UUID playerId = player.getUuid();
        List<Document> profileDocs = ProfileStore.listProfileDocumentsForPlayer(playerId);
        if (profileDocs.isEmpty()) {
            LOGGER.debug("No stored profiles found for {}", playerId);
            return;
        }
        for (Document doc : profileDocs) {
            if (doc == null) continue;
            String rawId = doc.getString("_id");
            UUID profileID;
            try {
                profileID = UUID.fromString(rawId);
            } catch (RuntimeException e) {
                LOGGER.warn("Skipping profile document with invalid _id '{}' for {}", rawId, playerId);
                continue;
            }

            SkyblockProfile existing = profiles.get(profileID);
            if (existing != null) {
                // Another online member (co-op) already has this profile loaded
                // in this JVM: reuse the live instance instead of overwriting it.
                ensureMember(existing, playerId);
                if (!player.getPlayerProfiles().containsKey(profileID)) {
                    player.addProfile(existing);
                }
                LOGGER.debug("Reusing already-loaded profile {} for {}", profileID, playerId);
                continue;
            }

            ProfileStore.awaitRemoteSave(profileID);
            SkyblockProfile profile = ProfileStore.loadProfileFromDocument(profileID, doc);
            if (profile == null) {
                LOGGER.warn("Failed to load profile {} for {}; skipping it", profileID, playerId);
                continue;
            }
            ensureMember(profile, playerId);
            register(profile);
            lastSavedAt.putIfAbsent(profileID, System.currentTimeMillis());
            player.addProfile(profile);
            LOGGER.debug("Loaded profile '{}' ({}) for {}", profile.profileName, profileID, playerId);
        }
    }

    private static ProfilePlayer ensureMember(SkyblockProfile profile, UUID playerId) {
        if (profile == null || playerId == null) return null;
        if (profile.profilePlayers == null) profile.profilePlayers = new ArrayList<>();
        for (ProfilePlayer pp : profile.profilePlayers) {
            if (pp != null && playerId.equals(pp.playerUUID)) return pp;
        }
        ProfilePlayer created = new ProfilePlayer(profile.profileID, playerId);
        profile.profilePlayers.add(created);
        LOGGER.warn("Profile {} was missing member entry for {}; created default member data",
                profile.profileID, playerId);
        return created;
    }

    public static void saveAllProfiles() {
        List<SkyblockProfile> snapshot = new ArrayList<>(profiles.values());
        if (snapshot.isEmpty()) return;
        long start = System.currentTimeMillis();
        Set<UUID> saved = ProfileStore.saveProfiles(snapshot);
        long now = System.currentTimeMillis();
        for (UUID id : saved) markSaved(id);
        LOGGER.info("Saved {}/{} profile(s) in {} ms", saved.size(), snapshot.size(), now - start);
        if (saved.size() < snapshot.size()) {
            LOGGER.warn("{} profile(s) failed to save during batch save", snapshot.size() - saved.size());
        }
    }

    /**
     * Throttled auto-save tick. Saves profiles that are dirty or have online
     * members and have not been persisted within {@link #getAutoSaveIntervalMs()}.
     * Safe to call from the server tick thread (or headless tests).
     */
    public static int autoSaveTick() {
        long now = System.currentTimeMillis();
        long interval = autoSaveIntervalMs;
        List<SkyblockProfile> due = new ArrayList<>();
        for (SkyblockProfile profile : profiles.values()) {
            if (profile == null || profile.profileID == null) continue;
            UUID id = profile.profileID;
            if (!profiles.containsKey(id)) continue;
            boolean dirty = dirtyProfiles.contains(id);
            long last = lastSavedAt.getOrDefault(id, 0L);
            if (now - last < interval) continue;
            if (!dirty && !hasOnlineMember(profile)) continue;
            due.add(profile);
        }
        if (due.isEmpty()) return 0;
        long start = System.currentTimeMillis();
        Set<UUID> saved = ProfileStore.saveProfiles(due);
        long done = System.currentTimeMillis();
        for (UUID id : saved) markSaved(id);
        if (!saved.isEmpty()) {
            LOGGER.debug("Auto-saved {} profile(s) in {} ms", saved.size(), done - start);
        }
        return saved.size();
    }

    private static boolean hasOnlineMember(SkyblockProfile profile) {
        if (profile == null || profile.profilePlayers == null) return false;
        for (ProfilePlayer pp : new ArrayList<>(profile.profilePlayers)) {
            if (pp == null || pp.skyblockPlayer == null) continue;
            try {
                if (pp.skyblockPlayer.isOnline()) return true;
            } catch (RuntimeException ignored) {
                // Headless/synthetic player instances may not support isOnline checks.
            }
        }
        return false;
    }

    public static long getAutoSaveIntervalMs() {
        return autoSaveIntervalMs;
    }

    /** Adjusts the auto-save throttle interval (0 = every tick). */
    public static void setAutoSaveInterval(long intervalMs) {
        autoSaveIntervalMs = Math.max(0L, intervalMs);
    }

    /**
     * Starts the periodic profile auto-save loop. Uses Minestom's scheduler when
     * available and falls back to a daemon timer in headless contexts.
     */
    public static synchronized void startAutoSave() {
        if (autoSaveStarted) return;
        autoSaveStarted = true;
        try {
            autoSaveTask = MinecraftServer.getSchedulerManager().submitTask(() -> {
                try {
                    autoSaveTick();
                } catch (RuntimeException e) {
                    LOGGER.error("Auto-save tick failed: {}", e.toString());
                }
                long delayMs = Math.max(1000L, autoSaveIntervalMs);
                return TaskSchedule.millis(delayMs);
            });
            LOGGER.info("Profile auto-save scheduled every {} ms", autoSaveIntervalMs);
        } catch (Throwable t) {
            long delay = Math.max(100L, autoSaveIntervalMs);
            ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "profile-autosave");
                thread.setDaemon(true);
                return thread;
            });
            fallbackExecutor = exec;
            fallbackFuture = exec.scheduleWithFixedDelay(() -> {
                try {
                    autoSaveTick();
                } catch (RuntimeException e) {
                    LOGGER.error("Auto-save tick failed: {}", e.toString());
                }
            }, delay, Math.max(100L, delay), TimeUnit.MILLISECONDS);
            LOGGER.warn("Minestom scheduler unavailable; using fallback profile auto-save timer ({} ms): {}",
                    delay, t.toString());
        }
    }

    public static synchronized void stopAutoSave() {
        if (!autoSaveStarted && autoSaveTask == null && fallbackExecutor == null) return;
        autoSaveStarted = false;
        Task task = autoSaveTask;
        autoSaveTask = null;
        if (task != null) {
            try {
                task.cancel();
            } catch (RuntimeException e) {
                LOGGER.debug("Failed to cancel auto-save task: {}", e.toString());
            }
        }
        ScheduledFuture<?> future = fallbackFuture;
        fallbackFuture = null;
        if (future != null) future.cancel(false);
        ScheduledExecutorService exec = fallbackExecutor;
        fallbackExecutor = null;
        if (exec != null) exec.shutdownNow();
    }

    /** Saves the active profile (if different) and switches the player to profileID. */
    public static boolean switchProfile(SkyblockPlayer player, UUID profileID) {
        if (player == null || profileID == null) return false;
        if (!player.getPlayerProfiles().containsKey(profileID)) return false;
        SkyblockProfile current = player.getActiveProfile();
        if (current != null && !profileID.equals(current.profileID)) {
            flushProfile(current.profileID);
        }
        player.setActiveProfile(profileID);
        lastSavedAt.putIfAbsent(profileID, System.currentTimeMillis());
        return true;
    }

    /**
     * Deletes a profile consistently: cancels pending auto-save (tombstone),
     * removes it from the registry and online player maps, and removes the
     * profile document + island data from SQLite.
     */
    public static boolean deleteProfile(UUID profileID) {
        if (profileID == null) return false;
        SkyblockProfile removed = profiles.remove(profileID);
        dirtyProfiles.remove(profileID);
        lastSavedAt.remove(profileID);
        if (removed != null && removed.profilePlayers != null) {
            for (ProfilePlayer pp : new ArrayList<>(removed.profilePlayers)) {
                if (pp == null || pp.skyblockPlayer == null) continue;
                SkyblockPlayer online = pp.skyblockPlayer;
                if (online.getActiveProfile() != null && profileID.equals(online.getActiveProfile().profileID)) {
                    LOGGER.warn("Deleting profile {} while player {} still has it active",
                            profileID, online.getUuid());
                }
                try {
                    online.getPlayerProfiles().remove(profileID);
                } catch (RuntimeException e) {
                    LOGGER.warn("Failed to remove deleted profile {} from player {} map: {}",
                            profileID, online.getUuid(), e.toString());
                }
            }
        }
        return ProfileStore.deleteProfile(profileID);
    }

    public static void unloadProfileForPlayer(SkyblockPlayer player) {
        if (player == null) return;
        for (SkyblockProfile profile : new ArrayList<>(player.getPlayerProfiles().values())) {
            if (profile == null || profile.profileID == null) continue;
            boolean activeElsewhere = false;
            if (profile.profilePlayers != null) {
                for (ProfilePlayer pp : new ArrayList<>(profile.profilePlayers)) {
                    if (pp == null) continue;
                    if (pp.skyblockPlayer == player) {
                        continue;
                    }
                    if (pp.skyblockPlayer != null && pp.skyblockPlayer.isOnline()) {
                        activeElsewhere = true;
                    }
                }
            }
            for (ProfilePlayer pp : new ArrayList<>(profile.profilePlayers != null
                    ? profile.profilePlayers : List.of())) {
                if (pp != null && pp.skyblockPlayer == player) {
                    pp.skyblockPlayer = null;
                }
            }
            if (!activeElsewhere) {
                if (dirtyProfiles.contains(profile.profileID)) {
                    flushProfile(profile.profileID);
                }
                if (profiles.remove(profile.profileID, profile)) {
                    dirtyProfiles.remove(profile.profileID);
                    lastSavedAt.remove(profile.profileID);
                    LOGGER.debug("Unloaded profile {} after {} disconnected", profile.profileID, player.getUuid());
                }
            }
        }
    }

    public static void register(SkyblockProfile profile) {
        if (profile == null || profile.profileID == null) {
            LOGGER.warn("Refusing to register profile with null id");
            return;
        }
        SkyblockProfile previous = profiles.put(profile.profileID, profile);
        if (previous != null && previous != profile) {
            LOGGER.warn("Replaced previously loaded profile instance for {}", profile.profileID);
        }
        if (profile.profilePlayers != null) {
            for (ProfilePlayer p : new ArrayList<>(profile.profilePlayers)) {
                if (p != null && p.skyblockPlayer != null) {
                    p.skyblockPlayer.addProfile(profile);
                }
            }
        }
    }
}
