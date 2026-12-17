package fun.ascent.skyblock.player.profiles;

import fun.ascent.common.redis.RedisManager;
import fun.ascent.database.Database;
import fun.ascent.database.SkyblockRepository;
import fun.ascent.skyblock.data.Datapoint;
import fun.ascent.skyblock.data.SkyblockDataHandler;
import fun.ascent.skyblock.data.impl.DatapointObject;
import fun.ascent.skyblock.hotm.HotmData;
import fun.ascent.skyblock.island.IslandManager;
import fun.ascent.skyblock.island.data.IslandDatabase;
import fun.ascent.skyblock.player.bestiary.BestiaryProgress;
import fun.ascent.skyblock.player.level.SkyblockLevel;
import fun.ascent.skyblock.player.skill.PlayerSkillData;
import fun.ascent.skyblock.quest.QuestData;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Hardened, schema-compatible persistence for SkyBlock profiles.
 *
 * <p>Writes are serialized per profile inside this JVM and into one SQLite
 * transaction when saving multiple profiles. All reads are defensive against
 * legacy/corrupted documents: invalid members are skipped, malformed values
 * fall back to defaults and defaults are repaired in memory.
 */
public final class ProfileStore {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProfileStore.class);
    public static final String COLLECTION = "skyblock_profiles";

    private static final ConcurrentHashMap<UUID, ReentrantLock> LOCKS = new ConcurrentHashMap<>();
    private static final Set<UUID> DELETED = ConcurrentHashMap.newKeySet();
    private static final AtomicLong LAST_REDIS_WARN = new AtomicLong(0L);
    private static final long REDIS_WARN_INTERVAL_MS = 60_000L;
    private static final long DEFAULT_BANK_LIMIT = 50_000_000L;

    private ProfileStore() {
    }

    // ------------------------------------------------------------------
    // Locks / tombstones
    // ------------------------------------------------------------------

    private static ReentrantLock lockFor(UUID profileID) {
        return LOCKS.computeIfAbsent(profileID, id -> new ReentrantLock());
    }

    /** Allows saving a freshly created (or freshly loaded) profile again. */
    public static void clearTombstone(UUID profileID) {
        if (profileID != null) DELETED.remove(profileID);
    }

    public static boolean isDeleted(UUID profileID) {
        return profileID != null && DELETED.contains(profileID);
    }

    // ------------------------------------------------------------------
    // Saving
    // ------------------------------------------------------------------

    public static boolean saveProfile(SkyblockProfile profile) {
        if (profile == null || profile.profileID == null) {
            LOGGER.warn("Refusing to save profile with null id");
            return false;
        }
        UUID profileID = profile.profileID;
        ReentrantLock lock = lockFor(profileID);
        lock.lock();
        boolean remoteLock = false;
        try {
            if (DELETED.contains(profileID)) {
                LOGGER.debug("Skipping save for deleted profile {}", profileID);
                return false;
            }
            if (!Database.isInitialized()) {
                LOGGER.error("Cannot save profile {}: database is not initialized", profileID);
                return false;
            }
            Document doc;
            try {
                doc = buildDocumentLocked(profile);
            } catch (RuntimeException e) {
                LOGGER.error("Failed to serialize profile {}: {}", profileID, e.toString());
                return false;
            }
            remoteLock = setRemoteSaveLock(profileID);
            try {
                SkyblockRepository.saveProfile(profileID, doc);
            } catch (RuntimeException e) {
                LOGGER.error("Failed to write profile {} to database: {}", profileID, e.toString());
                return false;
            }
            saveIslandSafely(profile, profileID);
            return true;
        } finally {
            if (remoteLock) clearRemoteSaveLock(profileID);
            lock.unlock();
        }
    }

    /**
     * Saves several profiles in one SQLite transaction (lock order is stable to
     * avoid deadlocks). Returns the ids that were successfully persisted.
     */
    public static Set<UUID> saveProfiles(Collection<SkyblockProfile> profiles) {
        if (profiles == null || profiles.isEmpty()) return Set.of();
        Map<UUID, SkyblockProfile> unique = new LinkedHashMap<>();
        for (SkyblockProfile profile : profiles) {
            if (profile == null || profile.profileID == null) {
                LOGGER.warn("Skipping profile with null id during batch save");
                continue;
            }
            unique.put(profile.profileID, profile);
        }
        if (unique.isEmpty()) return Set.of();
        if (!Database.isInitialized()) {
            LOGGER.error("Cannot save {} profile(s): database is not initialized", unique.size());
            return Set.of();
        }

        List<UUID> ordered = new ArrayList<>(unique.keySet());
        ordered.sort((a, b) -> a.toString().compareTo(b.toString()));
        List<ReentrantLock> acquired = new ArrayList<>(ordered.size());
        Set<UUID> remoteLocks = new HashSet<>();
        Set<UUID> saved = new LinkedHashSet<>();
        try {
            for (UUID id : ordered) {
                ReentrantLock lock = lockFor(id);
                lock.lock();
                acquired.add(lock);
            }
            Map<String, Document> docs = new LinkedHashMap<>();
            List<SkyblockProfile> toSave = new ArrayList<>();
            for (UUID id : ordered) {
                if (DELETED.contains(id)) continue;
                SkyblockProfile profile = unique.get(id);
                try {
                    docs.put(id.toString(), buildDocumentLocked(profile));
                    toSave.add(profile);
                } catch (RuntimeException e) {
                    LOGGER.error("Failed to serialize profile {} for batch save: {}", id, e.toString());
                }
            }
            if (docs.isEmpty()) return Set.of();

            for (String id : docs.keySet()) {
                UUID uuid = UUID.fromString(id);
                if (setRemoteSaveLock(uuid)) remoteLocks.add(uuid);
            }
            try {
                Database.putAll(COLLECTION, docs);
                saved.addAll(toSave.stream().map(p -> p.profileID).toList());
            } catch (RuntimeException e) {
                LOGGER.error("Failed to batch-save {} profile(s): {}", docs.size(), e.toString());
                return Set.of();
            }
            for (SkyblockProfile profile : toSave) {
                saveIslandSafely(profile, profile.profileID);
            }
            return saved;
        } finally {
            for (UUID id : remoteLocks) clearRemoteSaveLock(id);
            for (int i = acquired.size() - 1; i >= 0; i--) acquired.get(i).unlock();
        }
    }

    /** Builds the Mongo-style document for a profile without touching the DB. */
    public static Document buildDocument(SkyblockProfile profile) {
        if (profile == null || profile.profileID == null) return null;
        ReentrantLock lock = lockFor(profile.profileID);
        lock.lock();
        try {
            return buildDocumentLocked(profile);
        } finally {
            lock.unlock();
        }
    }

    private static Document buildDocumentLocked(SkyblockProfile profile) {
        Document doc = new Document();
        doc.put("name", profile.profileName != null ? profile.profileName : "Unknown");
        doc.put("minion_slots", profile.minionSlots);
        doc.put("minions_crafted", profile.minionsCrafted);
        List<String> uniqueMinions = new ArrayList<>();
        if (profile.uniqueMinionsCrafted != null) {
            for (String id : new ArrayList<>(profile.uniqueMinionsCrafted)) {
                if (id != null) uniqueMinions.add(id);
            }
        }
        doc.put("unique_minions_crafted", uniqueMinions);
        doc.put("lastUpdated", System.currentTimeMillis());

        Document collections = new Document();
        if (profile.unlockedCollections != null) {
            for (Map.Entry<String, Integer> entry : new ArrayList<>(profile.unlockedCollections.entrySet())) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    collections.put(entry.getKey(), entry.getValue());
                }
            }
        }
        doc.put("collections", collections);

        List<String> recipes = new ArrayList<>();
        if (profile.unlockedRecipes != null) {
            for (String recipe : new ArrayList<>(profile.unlockedRecipes)) {
                if (recipe != null) recipes.add(recipe);
            }
        }
        doc.put("recipes", recipes);

        doc.put("bank_coins", Double.isFinite(profile.bankCoins) ? profile.bankCoins : 0.0);
        doc.put("bank_limit", Double.isFinite(profile.bankLimit) && profile.bankLimit > 0
                ? profile.bankLimit : DEFAULT_BANK_LIMIT);
        doc.put("last_claimed_interest_month", Math.max(0L, profile.lastClaimedInterestMonth));

        List<Document> bankTxDocs = new ArrayList<>();
        if (profile.bankTransactions != null) {
            for (SkyblockProfile.BankTransaction tx : new ArrayList<>(profile.bankTransactions)) {
                if (tx == null) continue;
                Document txDoc = new Document();
                txDoc.put("timestamp", tx.timestamp());
                txDoc.put("amount", Double.isFinite(tx.amount()) ? tx.amount() : 0.0);
                txDoc.put("originator", tx.originator() != null ? tx.originator() : "");
                txDoc.put("type", tx.type() != null ? tx.type() : "UNKNOWN");
                bankTxDocs.add(txDoc);
            }
        }
        doc.put("bank_transactions", bankTxDocs);

        Document members = new Document();
        List<ProfilePlayer> players = profile.profilePlayers != null
                ? new ArrayList<>(profile.profilePlayers) : new ArrayList<>();
        for (ProfilePlayer pp : players) {
            if (pp == null || pp.playerUUID == null) continue;
            try {
                pp.update();
            } catch (RuntimeException e) {
                LOGGER.warn("Failed to sync live player {} for profile {} before save: {}",
                        pp.playerUUID, profile.profileID, e.toString());
            }
            try {
                SkyblockDataHandler handler = pp.getDataHandler();
                Document memberDoc = handler != null ? handler.save() : new Document();
                members.put(pp.playerUUID.toString(), memberDoc);
            } catch (RuntimeException e) {
                LOGGER.error("Failed to serialize member {} in profile {}; writing minimal record: {}",
                        pp.playerUUID, profile.profileID, e.toString());
                Document fallback = new Document();
                fallback.put("_owner", pp.playerUUID.toString());
                fallback.put("_id", profile.profileID.toString());
                members.put(pp.playerUUID.toString(), fallback);
            }
        }
        doc.put("members", members);
        return doc;
    }

    private static void saveIslandSafely(SkyblockProfile profile, UUID profileID) {
        if (profile == null || profile.island == null) return;
        try {
            // IslandDatabase talks directly to the shared SQLite connection; keep
            // its write serialized with Database's own synchronized operations.
            synchronized (Database.class) {
                profile.island.save();
            }
        } catch (RuntimeException e) {
            LOGGER.error("Failed to save island for profile {}: {}", profileID, e.toString());
        }
    }

    // ------------------------------------------------------------------
    // Deleting
    // ------------------------------------------------------------------

    /**
     * Deletes a profile document, its island row and tombstones the id so a
     * concurrent/stale save cannot resurrect it.
     */
    public static boolean deleteProfile(UUID profileID) {
        if (profileID == null) return false;
        DELETED.add(profileID);
        ReentrantLock lock = lockFor(profileID);
        lock.lock();
        boolean remoteLock = false;
        try {
            if (!Database.isInitialized()) {
                LOGGER.error("Cannot delete profile {}: database is not initialized", profileID);
                return false;
            }
            remoteLock = setRemoteSaveLock(profileID);
            boolean deleted = false;
            try {
                deleted = Database.delete(COLLECTION, profileID.toString());
            } catch (RuntimeException e) {
                LOGGER.error("Failed to delete profile document {}: {}", profileID, e.toString());
            }
            try {
                IslandManager.unloadIsland(profileID);
            } catch (RuntimeException e) {
                LOGGER.warn("Failed to unload island {} while deleting profile: {}", profileID, e.toString());
            }
            try {
                synchronized (Database.class) {
                    IslandDatabase.deleteIsland(profileID);
                }
            } catch (RuntimeException e) {
                LOGGER.error("Failed to delete island data for profile {}: {}", profileID, e.toString());
            }
            LOGGER.info("Deleted profile {} (documentDeleted={})", profileID, deleted);
            return deleted;
        } finally {
            if (remoteLock) clearRemoteSaveLock(profileID);
            lock.unlock();
        }
    }

    // ------------------------------------------------------------------
    // Loading
    // ------------------------------------------------------------------

    public static SkyblockProfile loadProfile(UUID profileID) {
        if (profileID == null) return null;
        Document doc;
        try {
            doc = SkyblockRepository.getProfile(profileID);
        } catch (RuntimeException e) {
            LOGGER.error("Failed to read profile {} from database: {}", profileID, e.toString());
            return null;
        }
        return loadProfileFromDocument(profileID, doc);
    }

    /**
     * Lists profile documents containing the player by scanning the collection
     * row-by-row. Corrupt JSON rows or invalid profile ids are logged and
     * skipped instead of aborting the whole login.
     */
    public static List<Document> listProfileDocumentsForPlayer(UUID playerUUID) {
        if (playerUUID == null) return List.of();
        if (!Database.isInitialized()) {
            LOGGER.error("Cannot list profiles for {}: database is not initialized", playerUUID);
            return List.of();
        }
        String memberKey = playerUUID.toString();
        List<Document> out = new ArrayList<>();
        synchronized (Database.class) {
            try (PreparedStatement ps = Database.connection().prepareStatement(
                    "SELECT id, json FROM documents WHERE collection = ?")) {
                ps.setString(1, COLLECTION);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String rowId = rs.getString(1);
                        String json = rs.getString(2);
                        Document doc;
                        try {
                            doc = Document.parse(json);
                        } catch (RuntimeException e) {
                            LOGGER.error("Skipping corrupt profile row '{}': {}", rowId, e.toString());
                            continue;
                        }
                        if (doc == null) continue;
                        String idStr = rowId != null ? rowId : doc.getString("_id");
                        UUID profileID = parseUuid(idStr);
                        if (profileID == null) {
                            LOGGER.warn("Skipping profile row with invalid UUID '{}'", rowId);
                            continue;
                        }
                        String embeddedId = doc.getString("_id");
                        if (!profileID.toString().equals(embeddedId)) {
                            if (embeddedId != null) {
                                LOGGER.warn("Profile row '{}' has mismatched embedded _id '{}'; using row id",
                                        rowId, embeddedId);
                            }
                            doc.put("_id", profileID.toString());
                        }
                        Document members = asDocument(doc.get("members"));
                        if (members != null && members.containsKey(memberKey)) {
                            out.add(doc);
                        }
                    }
                }
            } catch (SQLException | RuntimeException e) {
                LOGGER.error("Failed to list profiles for {}: {}", playerUUID, e.toString());
                return out;
            }
        }
        return out;
    }

    public static SkyblockProfile loadProfileFromDocument(UUID profileID, Document doc) {
        if (profileID == null || doc == null) return null;
        try {
            SkyblockProfile profile = new SkyblockProfile(new ArrayList<>());
            profile.profileID = profileID;
            profile.profileName = asString(doc.get("name"), null);
            profile.minionSlots = asInt(doc.get("minion_slots"), 5);
            profile.minionsCrafted = asInt(doc.get("minions_crafted"), 1);

            Object uniqueRaw = doc.get("unique_minions_crafted");
            if (uniqueRaw instanceof Collection<?> collection) {
                for (Object entry : collection) {
                    if (entry instanceof String s) {
                        profile.uniqueMinionsCrafted.add(s);
                    } else if (entry != null) {
                        LOGGER.debug("Profile {}: ignoring non-string unique minion entry {}", profileID, entry);
                    }
                }
            } else if (uniqueRaw != null) {
                LOGGER.warn("Profile {}: invalid unique_minions_crafted ({}), resetting to defaults",
                        profileID, uniqueRaw.getClass().getSimpleName());
            }

            profile.bankCoins = asDouble(doc.get("bank_coins"), 0.0);
            profile.bankLimit = asDouble(doc.get("bank_limit"), DEFAULT_BANK_LIMIT);
            profile.lastClaimedInterestMonth = asLong(doc.get("last_claimed_interest_month"), 0L);

            Object txRaw = doc.get("bank_transactions");
            if (txRaw instanceof Collection<?> txList) {
                for (Object rawTx : txList) {
                    Document txDoc = asDocument(rawTx);
                    if (txDoc == null) {
                        if (rawTx != null) LOGGER.debug("Profile {}: ignoring malformed bank transaction", profileID);
                        continue;
                    }
                    profile.bankTransactions.add(new SkyblockProfile.BankTransaction(
                            asLong(txDoc.get("timestamp"), 0L),
                            asDouble(txDoc.get("amount"), 0.0),
                            asString(txDoc.get("originator"), ""),
                            asString(txDoc.get("type"), "UNKNOWN")
                    ));
                }
            } else if (txRaw != null) {
                LOGGER.warn("Profile {}: invalid bank_transactions ({}), resetting to empty",
                        profileID, txRaw.getClass().getSimpleName());
            }

            Object collectionsRaw = doc.get("collections");
            Document collections = asDocument(collectionsRaw);
            if (collections != null) {
                for (String key : collections.keySet()) {
                    Object rawValue = collections.get(key);
                    Integer amount = asIntegerOrNull(rawValue);
                    if (key != null && amount != null) {
                        profile.unlockedCollections.put(key, amount);
                    } else if (rawValue != null) {
                        LOGGER.warn("Profile {}: ignoring invalid collection value for '{}'", profileID, key);
                    }
                }
            } else if (collectionsRaw != null) {
                LOGGER.warn("Profile {}: invalid collections ({}), resetting to empty",
                        profileID, collectionsRaw.getClass().getSimpleName());
            }

            Object recipesRaw = doc.get("recipes");
            if (recipesRaw instanceof Collection<?> recipes) {
                for (Object entry : recipes) {
                    if (entry instanceof String s) {
                        profile.unlockedRecipes.add(s);
                    } else if (entry != null) {
                        LOGGER.debug("Profile {}: ignoring non-string recipe entry {}", profileID, entry);
                    }
                }
            } else if (recipesRaw != null) {
                LOGGER.warn("Profile {}: invalid recipes ({}), resetting to empty",
                        profileID, recipesRaw.getClass().getSimpleName());
            }

            profile.profilePlayers = new ArrayList<>();
            Document membersDoc = asDocument(doc.get("members"));
            if (membersDoc != null) {
                for (String uuidStr : membersDoc.keySet()) {
                    UUID memberId = parseUuid(uuidStr);
                    if (memberId == null) {
                        LOGGER.warn("Profile {}: skipping invalid member UUID '{}'", profileID, uuidStr);
                        continue;
                    }
                    ProfilePlayer pp = new ProfilePlayer(profileID, memberId);
                    Object rawMember = membersDoc.get(uuidStr);
                    Document playerDoc = asDocument(rawMember);
                    if (playerDoc == null) {
                        LOGGER.warn("Profile {}: member {} has missing/corrupt data; using defaults",
                                profileID, memberId);
                    } else {
                        try {
                            pp.getDataHandler().load(playerDoc);
                        } catch (RuntimeException e) {
                            LOGGER.warn("Profile {}: failed to load member {}; keeping defaults for corrupt fields: {}",
                                    profileID, memberId, e.toString());
                        }
                    }
                    repairPlayerFields(pp);
                    profile.profilePlayers.add(pp);
                }
            } else if (doc.get("members") != null) {
                LOGGER.warn("Profile {}: invalid members field ({}), profile has no members",
                        profileID, doc.get("members").getClass().getSimpleName());
            }

            profile.postLoad();
            profile.generateIsland();
            DELETED.remove(profileID);
            return profile;
        } catch (RuntimeException e) {
            LOGGER.error("Failed to parse profile {}: {}", profileID, e.toString());
            return null;
        }
    }

    /**
     * Repairs missing/null ProfilePlayer fields from its datapoints without
     * triggering the live-player stat backfill (which expects stats to have
     * been synced first).
     */
    static void repairPlayerFields(ProfilePlayer pp) {
        if (pp == null) return;
        if (pp.stats == null) pp.stats = new HashMap<>();
        if (pp.skillData == null) pp.skillData = new PlayerSkillData();
        if (pp.level == null) pp.level = new SkyblockLevel();
        if (pp.hotmData == null) pp.hotmData = new HotmData();
        if (pp.bestiaryProgress == null) pp.bestiaryProgress = new BestiaryProgress();
        if (pp.questData == null) pp.questData = new QuestData();
        if (pp.inventory == null) pp.inventory = new ArrayList<>();
        if (pp.armor == null) pp.armor = new ArrayList<>();

        SkyblockDataHandler handler = pp.getDataHandler();
        if (handler == null) return;
        Object quests = datapointValue(handler, SkyblockDataHandler.Data.QUESTS);
        if (quests instanceof QuestData qd) pp.questData = qd;
        Object level = datapointValue(handler, SkyblockDataHandler.Data.LEVEL);
        if (level instanceof SkyblockLevel sl) pp.level = sl;
        Object hotm = datapointValue(handler, SkyblockDataHandler.Data.HOTM);
        if (hotm instanceof HotmData hd) {
            hd.postLoad();
            pp.hotmData = hd;
        } else {
            pp.hotmData.postLoad();
        }
        Object bestiary = datapointValue(handler, SkyblockDataHandler.Data.BESTIARY);
        if (bestiary instanceof BestiaryProgress bp) pp.bestiaryProgress = bp;
    }

    private static Object datapointValue(SkyblockDataHandler handler, SkyblockDataHandler.Data data) {
        Datapoint<?> dp = handler.get(data);
        return dp != null ? dp.getValue() : null;
    }

    // ------------------------------------------------------------------
    // Remote (Redis) save locks
    // ------------------------------------------------------------------

    /** Waits briefly for another server to finish saving the profile. */
    public static void awaitRemoteSave(UUID profileID) {
        if (profileID == null || !RedisManager.isInitialized()) return;
        long start = System.currentTimeMillis();
        final long timeoutMs = 5000L;
        while (true) {
            boolean saving;
            try {
                saving = RedisManager.get().isSaving(profileID.toString());
            } catch (RuntimeException e) {
                warnRedis("Failed to query save lock for " + profileID + ": " + e, e);
                return;
            }
            if (!saving) return;
            if (System.currentTimeMillis() - start > timeoutMs) {
                LOGGER.warn("Timed out after {} ms waiting for save lock on profile {}", timeoutMs, profileID);
                return;
            }
            try {
                Thread.sleep(100L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LOGGER.warn("Interrupted while waiting for save lock on profile {}", profileID);
                return;
            }
        }
    }

    private static boolean setRemoteSaveLock(UUID profileID) {
        if (!RedisManager.isInitialized()) return false;
        try {
            RedisManager.get().setSavingLock(profileID.toString());
            return true;
        } catch (RuntimeException e) {
            warnRedis("Failed to set save lock for " + profileID + ": " + e, e);
            return false;
        }
    }

    private static void clearRemoteSaveLock(UUID profileID) {
        if (!RedisManager.isInitialized()) return;
        try {
            RedisManager.get().clearSavingLock(profileID.toString());
        } catch (RuntimeException e) {
            warnRedis("Failed to clear save lock for " + profileID + ": " + e, e);
        }
    }

    private static void warnRedis(String message, RuntimeException e) {
        long now = System.currentTimeMillis();
        long last = LAST_REDIS_WARN.get();
        if (now - last >= REDIS_WARN_INTERVAL_MS && LAST_REDIS_WARN.compareAndSet(last, now)) {
            LOGGER.warn("{}", message);
        } else {
            LOGGER.debug("{}", message, e);
        }
    }

    // ------------------------------------------------------------------
    // Defensive parsing helpers
    // ------------------------------------------------------------------

    private static UUID parseUuid(String value) {
        if (value == null) return null;
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String asString(Object value, String fallback) {
        if (value == null) return fallback;
        if (value instanceof String s) return s;
        return String.valueOf(value);
    }

    private static int asInt(Object value, int fallback) {
        Integer parsed = asIntegerOrNull(value);
        return parsed != null ? parsed : fallback;
    }

    private static Integer asIntegerOrNull(Object value) {
        if (value instanceof Number n) {
            double d = n.doubleValue();
            if (!Double.isFinite(d)) return null;
            return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, d));
        }
        if (value instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException e) {
                try {
                    double d = Double.parseDouble(s.trim());
                    if (!Double.isFinite(d)) return null;
                    return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, d));
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private static long asLong(Object value, long fallback) {
        if (value instanceof Number n) {
            double d = n.doubleValue();
            if (!Double.isFinite(d)) return fallback;
            return n.longValue();
        }
        if (value instanceof String s) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException e) {
                try {
                    double d = Double.parseDouble(s.trim());
                    return Double.isFinite(d) ? (long) d : fallback;
                } catch (NumberFormatException ignored) {
                    return fallback;
                }
            }
        }
        return fallback;
    }

    private static double asDouble(Object value, double fallback) {
        if (value instanceof Number n) {
            double d = n.doubleValue();
            return Double.isFinite(d) ? d : fallback;
        }
        if (value instanceof String s) {
            try {
                double d = Double.parseDouble(s.trim());
                return Double.isFinite(d) ? d : fallback;
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static Document asDocument(Object value) {
        if (value instanceof Document d) return d;
        if (value instanceof Map<?, ?> map) {
            Document out = new Document();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null) out.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            return out;
        }
        return null;
    }

    /** Test/diagnostic helper: number of locks currently tracked. */
    public static int trackedLocks() {
        return LOCKS.size();
    }
}
